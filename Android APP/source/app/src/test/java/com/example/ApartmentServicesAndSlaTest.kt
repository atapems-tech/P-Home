package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.AppDatabase
import com.example.data.model.BuildingEntity
import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.RepairOrderStatus
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.VisitorLogEntity
import com.example.data.repository.BuildingRepository
import com.example.data.security.AuthPreferences
import com.example.data.sync.DefaultCloudBuildingService
import com.example.data.sync.FirestoreSyncSummary
import com.example.data.sync.RoomFirestoreSyncService
import com.example.data.sync.StoreAndForwardRelay
import com.example.data.sync.SyncManager
import com.example.util.ScheduledServiceStatus
import com.example.util.TicketingIntelligenceEngine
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
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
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
import java.io.File
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class ApartmentServicesAndSlaTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var syncScope: CoroutineScope
    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var authPreferences: AuthPreferences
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
        override suspend fun syncBuildingInfo(buildingId: String): Boolean = true
        override fun observeFirestoreResidents(buildingId: String): Flow<List<ResidentInfoEntity>> = emptyFlow()
        override fun observeFirestoreVisitorLogs(buildingId: String): Flow<List<VisitorLogEntity>> = emptyFlow()
    }

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        syncScope = CoroutineScope(SupervisorJob() + testDispatcher)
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
            firestoreSyncService = stubFirestoreSync
        )
    }

    @After
    fun tearDown() {
        syncScope.cancel()
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `ticketing intelligence engine evaluates sla, persian triage, safety warnings, and duplicates`() {
        val now = 1_750_000_000_000L
        val emergencyOpen = MaintenanceTicketEntity(
            id = "tkt-1",
            buildingId = "bld-1",
            title = "بوی گاز در پارکینگ",
            category = "FACILITIES",
            description = "بوی شدید گاز در طبقه منفی یک",
            unitId = "u-1",
            unitNumber = 1,
            residentName = "احمدی",
            priority = "EMERGENCY",
            status = "Submitted",
            createdDate = "1404/05/10",
            supporterUnitsCsv = "1",
            supporterCount = 1,
            createdTimestamp = now - TimeUnit.HOURS.toMillis(5)
        )
        val breachedSla = TicketingIntelligenceEngine.evaluateTicketSla(emergencyOpen, now = now)
        assertTrue(breachedSla.isBreached)
        assertEquals(3, breachedSla.targetHours)
        assertEquals(-2, breachedSla.remainingHours)

        val resolvedSla = TicketingIntelligenceEngine.evaluateTicketSla(
            emergencyOpen.copy(status = "Resolved"),
            now = now
        )
        assertTrue(resolvedSla.isResolved)
        assertFalse(resolvedSla.isBreached)

        val gasTriage = TicketingIntelligenceEngine.analyzeFaultText("بوی گاز", "نشتی شدید در راهرو")
        assertEquals("EMERGENCY", gasTriage.suggestedPriority)
        assertNotNull(gasTriage.safetyAlert)

        val elevTriage = TicketingIntelligenceEngine.analyzeFaultText("توقف کابین آسانسور", "لرزش و توقف بین طبقه")
        assertEquals("ELEVATOR", elevTriage.suggestedCategory)
        assertEquals("HIGH", elevTriage.suggestedPriority)

        val closedDuplicate = emergencyOpen.copy(id = "tkt-closed", status = "Resolved")
        val matches = TicketingIntelligenceEngine.findSimilarOpenTickets(
            title = "بوی گاز پارکینگ",
            description = "مشکل در منفی یک",
            category = "FACILITIES",
            existingTickets = listOf(emergencyOpen, closedDuplicate)
        )
        assertEquals(1, matches.size)
        assertEquals("tkt-1", matches.first().id)
    }

    @Test
    fun `collective ticket endorsement is idempotent per unit`() = runTest {
        val ticket = MaintenanceTicketEntity(
            id = "tkt-shared-1",
            buildingId = "bld-1",
            title = "خرابی پمپ آب",
            category = "FACILITIES",
            description = "افت فشار آب طبقات بالا",
            unitId = "u-1",
            unitNumber = 1,
            residentName = "واحد ۱",
            priority = "HIGH",
            status = "Submitted",
            createdDate = "1404/05/10",
            supporterUnitsCsv = "1",
            supporterCount = 1
        )
        database.buildingDao().insertTicket(ticket)

        assertTrue(repository.endorseTicket("tkt-shared-1", 2, "رضایی"))
        // Duplicate endorsement from unit 2 must return false and not inflate supporterCount
        assertFalse(repository.endorseTicket("tkt-shared-1", 2, "رضایی"))
        assertTrue(repository.endorseTicket("tkt-shared-1", 3, "کاظمی"))

        val updated = database.buildingDao().getTicketById("tkt-shared-1")
        assertNotNull(updated)
        assertEquals(3, updated!!.supporterCount)
        assertEquals("1,2,3", updated.supporterUnitsCsv)
    }

    @Test
    fun `preventive service lifecycle creates order and advances schedule on completion or resets on cancel`() = runTest {
        database.buildingDao().insertOrUpdateBuilding(
            BuildingEntity(
                id = "bld-srv-1",
                name = "برج ارکیده",
                address = "تهران",
                totalUnits = 8,
                managerPhone = "09120000000"
            )
        )

        val addedCount = repository.addPresetScheduledServices(
            buildingId = "bld-srv-1",
            presetKeys = setOf("ELEVATOR_MONTHLY", "HVAC_SEASONAL"),
            dueImmediately = true
        )
        assertEquals(2, addedCount)
        // Re-adding the same presets skips duplicates
        assertEquals(0, repository.addPresetScheduledServices("bld-srv-1", setOf("ELEVATOR_MONTHLY")))

        val services = database.scheduledServiceDao().getAllScheduledServices()
            .filter { it.buildingId == "bld-srv-1" }
        assertEquals(2, services.size)
        val elevService = services.first { it.serviceCategory == "ELEVATOR" }
        assertEquals(ScheduledServiceStatus.OVERDUE, TicketingIntelligenceEngine.evaluateScheduledServiceStatus(elevService))

        // Trigger repair order from scheduled service
        val linkedOrder = repository.triggerScheduledServiceOrder(elevService.id)
        assertNotNull(linkedOrder)
        assertTrue(linkedOrder!!.orderCode.startsWith("PM-"))

        val inProgressService = database.scheduledServiceDao().getScheduledServiceById(elevService.id)!!
        assertEquals(linkedOrder.id, inProgressService.activeOrderId)
        assertEquals(
            ScheduledServiceStatus.IN_ORDER,
            TicketingIntelligenceEngine.evaluateScheduledServiceStatus(inProgressService)
        )

        // Completing / settling the linked order clears activeOrderId and advances nextDueTimestamp by intervalDays
        repository.settleRepairOrderAsExpense(linkedOrder.id)
        val completedService = database.scheduledServiceDao().getScheduledServiceById(elevService.id)!!
        assertNull(completedService.activeOrderId)
        assertEquals(linkedOrder.orderCode, completedService.lastCompletedOrderCode)
        assertTrue(completedService.lastCompletedTimestamp > 0L)
        val expectedMinDue = completedService.lastCompletedTimestamp + (completedService.intervalDays * 86_400_000L)
        assertEquals(expectedMinDue, completedService.nextDueTimestamp)
        assertEquals(
            ScheduledServiceStatus.UP_TO_DATE,
            TicketingIntelligenceEngine.evaluateScheduledServiceStatus(
                completedService,
                now = completedService.lastCompletedTimestamp + 1000L
            )
        )

        // Trigger second service and cancel its order -> activeOrderId is cleared cleanly
        val hvacService = services.first { it.serviceCategory == "HVAC" }
        val hvacOrder = repository.triggerScheduledServiceOrder(hvacService.id)!!
        repository.cancelRepairOrder(hvacOrder.id, "تغییر زمان بازدید")
        val cancelledHvac = database.scheduledServiceDao().getScheduledServiceById(hvacService.id)!!
        assertNull(cancelledHvac.activeOrderId)
        assertEquals(RepairOrderStatus.CANCELLED, database.repairOrderDao().getRepairOrderById(hvacOrder.id)?.status)
    }

    @Test
    fun `migration 10 to 11 preserves existing tickets and creates scheduled_services table`() {
        val dbFile = File(context.cacheDir, "test_migration_10_11_${System.nanoTime()}.db")
        if (dbFile.exists()) dbFile.delete()

        val rawDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `maintenance_tickets` (
                `id` TEXT NOT NULL,
                `buildingId` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `category` TEXT NOT NULL,
                `description` TEXT NOT NULL,
                `attachmentImageUrl` TEXT NOT NULL,
                `unitId` TEXT NOT NULL,
                `unitNumber` INTEGER NOT NULL,
                `residentName` TEXT NOT NULL,
                `priority` TEXT NOT NULL,
                `status` TEXT NOT NULL,
                `managerResponse` TEXT NOT NULL,
                `createdDate` TEXT NOT NULL,
                `resolvedDate` TEXT,
                `updatedAt` INTEGER NOT NULL,
                `syncStatus` TEXT NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        rawDb.execSQL(
            """
            INSERT INTO `maintenance_tickets`
            VALUES ('legacy-tkt-1', 'bld-legacy', 'لامپ راهرو', 'LIGHTING', 'سوخته است', '', 'u-5', 5, 'سعیدی', 'Normal', 'Submitted', '', '1404/01/15', NULL, 1700000000000, 'SYNCED')
            """.trimIndent()
        )
        rawDb.execSQL("PRAGMA user_version = 10")
        rawDb.close()

        val reopenedSupportDb = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory()
            .create(
                androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                    .name(dbFile.absolutePath)
                    .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(11) {
                        override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {}
                        override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                            if (oldVersion == 10 && newVersion == 11) {
                                AppDatabase.MIGRATION_10_11.migrate(db)
                            }
                        }
                    })
                    .build()
            )
        val migratedDb = reopenedSupportDb.writableDatabase
        migratedDb.query("SELECT supporterCount, supporterUnitsCsv, createdTimestamp FROM maintenance_tickets WHERE id = 'legacy-tkt-1'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1, cursor.getInt(0))
            assertEquals("", cursor.getString(1))
            assertEquals(0L, cursor.getLong(2))
        }
        migratedDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='scheduled_services'").use { cursor ->
            assertTrue(cursor.moveToFirst())
        }
        reopenedSupportDb.close()
        dbFile.delete()
    }
}
