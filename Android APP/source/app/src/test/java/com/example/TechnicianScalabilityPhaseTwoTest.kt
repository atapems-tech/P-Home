package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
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
import com.example.data.model.TechnicianLiveLocationEntity
import com.example.data.model.VisitorLogEntity
import com.example.data.repository.BuildingRepository
import com.example.data.security.AuthPreferences
import com.example.data.security.DataAccessPolicyEngine
import com.example.data.sync.FirestoreSyncSummary
import com.example.data.sync.RepairFirestoreSyncMappers
import com.example.data.sync.RoomFirestoreSyncService
import com.example.data.sync.StoreAndForwardRelay
import com.example.ui.components.matchesTechnicianOrder
import com.example.util.PersianDateUtil
import com.example.util.ShamsiDateRange
import com.example.util.TechnicianEarningsAnalytics
import com.example.util.TechnicianEarningsPeriod
import com.example.util.TechnicianSettlementAnalytics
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TechnicianScalabilityPhaseTwoTest {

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
    fun technicianId_persistsOnClaimAndDispatchAndSurvivesRenameAndDuplicates(): Unit = runBlocking {
        val techA = TechnicianEntity(
            id = "tech_id_A",
            buildingId = "bld-p2",
            fullName = "علی رضایی",
            phoneNumber = "09121111111",
            companyName = "تأسیسات الف",
            specialtiesCsv = RepairServiceCategory.ELEVATOR,
            isOnline = true,
            isVerified = true
        )
        val techB = TechnicianEntity(
            id = "tech_id_B",
            buildingId = "bld-p2",
            fullName = "علی رضایی", // duplicate full name!
            phoneNumber = "09122222222",
            companyName = "تأسیسات ب",
            specialtiesCsv = RepairServiceCategory.PLUMBING,
            isOnline = true,
            isVerified = true
        )
        repository.registerOrUpdateTechnician(techA)
        repository.registerOrUpdateTechnician(techB)

        // Claim flow sets technicianId
        val claimOrder = RepairOrderEntity(
            id = "ord_claim_id",
            buildingId = "bld-p2",
            orderCode = "ORD-P201",
            unitId = "u-1",
            unitNumber = 1,
            requestedByName = "مدیر",
            scope = RepairOrderScope.COMMON_AREA,
            serviceCategory = RepairServiceCategory.ELEVATOR,
            title = "تعمیر ترمز آسانسور",
            urgency = RepairUrgency.HIGH,
            status = RepairOrderStatus.REQUESTED
        )
        repository.createRepairOrder(claimOrder)
        val offer = repository.allTechnicianNotifications.first().first { it.orderId == claimOrder.id && it.technicianId == techA.id }
        assertTrue(repository.acceptRepairOffer(offer.id, techA.id, "صبح"))

        val claimed = repository.getRepairOrderById(claimOrder.id)
        assertEquals(techA.id, claimed?.technicianId)

        // Manual dispatch sets technicianId
        val manualOrder = claimOrder.copy(
            id = "ord_manual_id",
            orderCode = "ORD-P202",
            serviceCategory = RepairServiceCategory.PLUMBING,
            title = "نشتی لوله طبقه اول",
            status = RepairOrderStatus.COMPLETED,
            finalCost = 2_000_000L,
            scheduledDate = PersianDateUtil.todayJalali()
        )
        buildingDao.insertRepairOrder(manualOrder)
        repository.dispatchRepairTechnician(
            orderId = manualOrder.id,
            technicianName = techB.fullName,
            technicianPhone = techB.phoneNumber,
            vendorCompany = techB.companyName,
            scheduledDate = PersianDateUtil.todayJalali(),
            managerNote = "",
            technicianId = techB.id
        )
        val dispatched = repository.getRepairOrderById(manualOrder.id)
        assertEquals(techB.id, dispatched?.technicianId)

        // Rename & change phone on techA -> still matches ONLY its own order!
        val renamedTechA = techA.copy(fullName = "مهندس علی رضایی راد", phoneNumber = "09998887766")
        val completedA = claimed!!.copy(status = RepairOrderStatus.COMPLETED, finalCost = 1_500_000L, scheduledDate = PersianDateUtil.todayJalali())
        val completedB = dispatched!!.copy(status = RepairOrderStatus.COMPLETED, finalCost = 2_000_000L, scheduledDate = PersianDateUtil.todayJalali())

        assertTrue(TechnicianEarningsAnalytics.matchesTechnician(renamedTechA, completedA))
        assertFalse(TechnicianEarningsAnalytics.matchesTechnician(renamedTechA, completedB))
        assertTrue(DataAccessPolicyEngine.matchesTechnicianAndOrder(renamedTechA, completedA))
        assertFalse(DataAccessPolicyEngine.matchesTechnicianAndOrder(renamedTechA, completedB))
        assertTrue(matchesTechnicianOrder(renamedTechA, completedA))
        assertFalse(matchesTechnicianOrder(renamedTechA, completedB))

        // Settlement report keeps duplicate-name technicians strictly separated by technicianId
        val today = PersianDateUtil.currentJalaliDate()
        val report = TechnicianSettlementAnalytics.buildReport(
            technicians = listOf(renamedTechA, techB),
            allOrders = listOf(completedA, completedB),
            range = ShamsiDateRange(com.example.util.ShamsiRangePreset.THIS_MONTH, today, today),
            today = today
        )
        assertEquals(2, report.rows.size)
        val rowA = report.rows.first { it.technician?.id == techA.id }
        val rowB = report.rows.first { it.technician?.id == techB.id }
        assertEquals(1_500_000L, rowA.totalAmount)
        assertEquals(2_000_000L, rowB.totalAmount)
    }

    @Test
    fun daoSearchFilterCountAndPagination_workDirectlyInSqlite(): Unit = runBlocking {
        (1..60).forEach { i ->
            val cat = when {
                i % 3 == 0 -> RepairServiceCategory.ELEVATOR
                i % 3 == 1 -> RepairServiceCategory.PLUMBING
                else -> RepairServiceCategory.HVAC
            }
            buildingDao.insertTechnician(
                TechnicianEntity(
                    id = "sql_tech_$i",
                    buildingId = "bld-p2",
                    fullName = "تکنسین $i",
                    phoneNumber = "0912300%04d".format(i),
                    companyName = if (i == 55) "شرکت ویژه پارس" else "شرکت $i",
                    specialtiesCsv = if (i == 3) "${RepairServiceCategory.ELEVATOR},${RepairServiceCategory.ELECTRICAL}" else cat,
                    isOnline = i <= 40,
                    isVerified = i <= 50,
                    completedJobsCount = 100 - i,
                    ratingAverage = 4.8,
                    createdTimestamp = 1_000L + i
                )
            )
        }

        assertEquals(60, buildingDao.countTechnicians())
        val page1 = buildingDao.searchTechniciansPaged("", "ALL", "ALL", limit = 25, offset = 0)
        val page2 = buildingDao.searchTechniciansPaged("", "ALL", "ALL", limit = 25, offset = 25)
        val page3 = buildingDao.searchTechniciansPaged("", "ALL", "ALL", limit = 25, offset = 50)
        assertEquals(25, page1.size)
        assertEquals(25, page2.size)
        assertEquals(10, page3.size)
        assertTrue((page1.map { it.id } + page2.map { it.id } + page3.map { it.id }).toSet().size == 60)

        // Category exact boundary filter
        val elevCount = buildingDao.countTechniciansFilteredFlow("", "ALL", RepairServiceCategory.ELEVATOR).first()
        assertEquals(20, elevCount)

        // Pending verify filter
        val pendingVerify = buildingDao.searchTechniciansPaged("", "PENDING_VERIFY", "ALL", limit = 50, offset = 0)
        assertEquals(10, pendingVerify.size)
        assertTrue(pendingVerify.all { !it.isVerified })

        // Direct SQL company search
        val companyMatches = buildingDao.searchTechniciansPaged("ویژه پارس", "ALL", "ALL", limit = 10, offset = 0)
        assertEquals(1, companyMatches.size)
        assertEquals("sql_tech_55", companyMatches.first().id)

        // Direct SQL phone search
        val phoneMatches = buildingDao.searchTechniciansPaged("09123000042", "ALL", "ALL", limit = 10, offset = 0)
        assertEquals(1, phoneMatches.size)
        assertEquals("sql_tech_42", phoneMatches.first().id)
    }

    @Test
    fun liveLocations_areStoredSeparatelyWithoutMutatingTechnicianProfile(): Unit = runBlocking {
        val originalUpdatedAt = 123_456L
        val tech = TechnicianEntity(
            id = "tech_gps_1",
            buildingId = "bld-p2",
            fullName = "سرویس‌کار نقشه",
            phoneNumber = "09129991111",
            specialtiesCsv = RepairServiceCategory.ELECTRICAL,
            latitude = null,
            longitude = null,
            currentZone = "",
            locationUpdatedAt = 0L,
            updatedTimestamp = originalUpdatedAt
        )
        buildingDao.insertTechnician(tech)

        repository.updateTechnicianLocation(
            techId = tech.id,
            latitude = 35.7891,
            longitude = 51.3752,
            currentZone = "سعادت‌آباد • ۲۵۰ متر تا ساختمان"
        )

        // Profile row remains untouched!
        val profileAfter = repository.getTechnicianById(tech.id)
        assertNotNull(profileAfter)
        assertEquals(originalUpdatedAt, profileAfter?.updatedTimestamp)
        assertNull(profileAfter?.latitude)

        // Dedicated live location table holds the GPS ping!
        val live = repository.getLiveLocationByTechId(tech.id)
        assertNotNull(live)
        assertEquals(35.7891, live!!.latitude!!, 0.0001)
        assertEquals(51.3752, live.longitude!!, 0.0001)
        assertEquals("سعادت‌آباد • ۲۵۰ متر تا ساختمان", live.currentZone)

        // Overlay helper merges cleanly for map & UI consumers
        val overlaid = profileAfter!!.withLiveLocation(live)
        assertEquals(35.7891, overlaid.latitude!!, 0.0001)
        assertEquals("سعادت‌آباد • ۲۵۰ متر تا ساختمان", overlaid.currentZone)

        // Firestore profile update maps omit volatile GPS fields; order maps include technicianId
        val selfUpdate = RepairFirestoreSyncMappers.mapTechnicianToSelfUpdateMap(overlaid)
        assertFalse(selfUpdate.containsKey("latitude"))
        assertFalse(selfUpdate.containsKey("longitude"))
        assertFalse(selfUpdate.containsKey("currentZone"))
        assertFalse(selfUpdate.containsKey("locationUpdatedAt"))

        val liveMap = RepairFirestoreSyncMappers.mapLiveLocationToMap(live, "bld-p2", "uid-1")
        assertEquals("tech_gps_1", liveMap["technicianId"])
        assertEquals(35.7891, liveMap["latitude"])

        val orderMap = RepairFirestoreSyncMappers.mapRepairOrderToCreateMap(
            RepairOrderEntity(
                id = "ord_map",
                buildingId = "bld-p2",
                unitId = "u1",
                unitNumber = 1,
                requestedByName = "مدیر",
                title = "تست نگاشت",
                technicianId = "tech_gps_1"
            ),
            buildingId = "bld-p2",
            uid = "uid-1"
        )
        assertEquals("tech_gps_1", orderMap["technicianId"])
    }

    @Test
    fun migration12To13_backfillsTechnicianIdAndLiveLocations() {
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(null) // in-memory SQLite
                .callback(object : SupportSQLiteOpenHelper.Callback(12) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE `technicians` (
                                `id` TEXT NOT NULL PRIMARY KEY,
                                `buildingId` TEXT NOT NULL,
                                `userId` TEXT NOT NULL,
                                `fullName` TEXT NOT NULL,
                                `phoneNumber` TEXT NOT NULL,
                                `companyName` TEXT NOT NULL,
                                `specialtiesCsv` TEXT NOT NULL,
                                `isOnline` INTEGER NOT NULL,
                                `isVerified` INTEGER NOT NULL,
                                `ratingAverage` REAL NOT NULL,
                                `completedJobsCount` INTEGER NOT NULL,
                                `latitude` REAL,
                                `longitude` REAL,
                                `currentZone` TEXT NOT NULL,
                                `locationUpdatedAt` INTEGER NOT NULL,
                                `createdTimestamp` INTEGER NOT NULL,
                                `updatedTimestamp` INTEGER NOT NULL,
                                `updatedAt` INTEGER NOT NULL,
                                `syncStatus` TEXT NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE `repair_orders` (
                                `id` TEXT NOT NULL PRIMARY KEY,
                                `buildingId` TEXT NOT NULL,
                                `orderCode` TEXT NOT NULL,
                                `linkedTicketId` TEXT,
                                `unitId` TEXT NOT NULL,
                                `unitNumber` INTEGER NOT NULL,
                                `requestedByName` TEXT NOT NULL,
                                `requestedByRole` TEXT NOT NULL,
                                `scope` TEXT NOT NULL,
                                `serviceCategory` TEXT NOT NULL,
                                `title` TEXT NOT NULL,
                                `description` TEXT NOT NULL,
                                `preferredTimeSlot` TEXT NOT NULL,
                                `urgency` TEXT NOT NULL,
                                `status` TEXT NOT NULL,
                                `technicianName` TEXT NOT NULL,
                                `technicianPhone` TEXT NOT NULL,
                                `vendorCompany` TEXT NOT NULL,
                                `scheduledDate` TEXT NOT NULL,
                                `estimatedCost` INTEGER NOT NULL,
                                `finalCost` INTEGER NOT NULL,
                                `partsSummary` TEXT NOT NULL,
                                `managerNote` TEXT NOT NULL,
                                `residentRating` INTEGER NOT NULL,
                                `residentFeedback` TEXT NOT NULL,
                                `expenseId` TEXT,
                                `isPaidFromFund` INTEGER NOT NULL,
                                `createdTimestamp` INTEGER NOT NULL,
                                `updatedTimestamp` INTEGER NOT NULL,
                                `completedTimestamp` INTEGER,
                                `updatedAt` INTEGER NOT NULL,
                                `syncStatus` TEXT NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO `technicians` VALUES (
                                't-mig-1', 'bld-1', 'u-1', 'مهندس رضا کریمی', '09125550001', 'شرکت مهر',
                                'ELEVATOR', 1, 1, 4.9, 10, 35.75, 51.41, 'ونک', 999000, 1000, 2000, 2000, 'SYNCED'
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO `repair_orders` VALUES (
                                'o-mig-1', 'bld-1', 'ORD-101', NULL, 'unit-1', 1, 'مدیر', 'MANAGER',
                                'COMMON_AREA', 'ELEVATOR', 'سرویس آسانسور', '', 'صبح', 'NORMAL', 'COMPLETED',
                                'مهندس رضا کریمی', '09125550001', 'شرکت مهر', '1405/10/01', 1000, 1200,
                                '', '', 0, '', NULL, 0, 1000, 2000, 2000, 2000, 'SYNCED'
                            )
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        val db = helper.writableDatabase
        AppDatabase.MIGRATION_12_13.migrate(db)

        db.query("SELECT `technicianId` FROM `repair_orders` WHERE `id` = 'o-mig-1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("t-mig-1", c.getString(0))
        }
        db.query("SELECT `latitude`, `longitude`, `currentZone`, `updatedAt` FROM `technician_live_locations` WHERE `technicianId` = 't-mig-1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(35.75, c.getDouble(0), 0.0001)
            assertEquals(51.41, c.getDouble(1), 0.0001)
            assertEquals("ونک", c.getString(2))
            assertEquals(999000L, c.getLong(3))
        }
        helper.close()
    }
}
