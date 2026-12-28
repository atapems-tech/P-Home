package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.AppDatabase
import com.example.data.model.BuildingEntity
import com.example.data.model.ChargeRuleEntity
import com.example.data.model.FinancialPeriodEntity
import com.example.data.model.ManagerEntity
import com.example.data.model.RepairOrderScope
import com.example.data.model.RepairServiceCategory
import com.example.data.model.RepairUrgency
import com.example.data.model.TechnicianNotificationEntity
import com.example.data.model.TechnicianOfferStatus
import com.example.data.repository.BuildingRepository
import com.example.data.security.AuthPreferences
import com.example.data.sync.DefaultRoomFirestoreSyncService
import com.example.data.sync.FirestoreSyncMappers
import com.example.data.sync.StoreAndForwardRelay
import com.example.data.sync.StructureSyncMappers
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class UnifiedSyncAndEntitiesTest {

    private lateinit var context: Context

    @Before
    fun setup() {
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
    }

    @Test
    fun `migration 9 to 10 preserves rows and adds updatedAt and syncStatus columns`() {
        val dbName = "migration_9_10_test.db"
        context.deleteDatabase(dbName)

        val callback = object : SupportSQLiteOpenHelper.Callback(9) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS building_config (id TEXT PRIMARY KEY NOT NULL, buildingName TEXT NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS buildings (id TEXT PRIMARY KEY NOT NULL, name TEXT NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS units (id TEXT PRIMARY KEY NOT NULL, buildingId TEXT NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS charge_rules (id TEXT PRIMARY KEY NOT NULL, buildingId TEXT NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS financial_periods (id TEXT PRIMARY KEY NOT NULL, buildingId TEXT NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS expenses (id TEXT PRIMARY KEY NOT NULL, buildingId TEXT NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS payment_receipts (id TEXT PRIMARY KEY NOT NULL, buildingId TEXT NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS maintenance_tickets (id TEXT PRIMARY KEY NOT NULL, buildingId TEXT NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS announcements (id TEXT PRIMARY KEY NOT NULL, buildingId TEXT NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS audit_logs (id TEXT PRIMARY KEY NOT NULL, buildingId TEXT NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS resident_cache (id TEXT PRIMARY KEY NOT NULL, buildingId TEXT NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS visitor_logs (id TEXT PRIMARY KEY NOT NULL, buildingId TEXT NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS repair_orders (id TEXT PRIMARY KEY NOT NULL, buildingId TEXT NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS technicians (id TEXT PRIMARY KEY NOT NULL, buildingId TEXT NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS technician_notifications (id TEXT PRIMARY KEY NOT NULL, buildingId TEXT NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS managers (id TEXT PRIMARY KEY NOT NULL, buildingId TEXT NOT NULL)")

                db.execSQL("INSERT INTO buildings (id, name) VALUES ('bld-v9', 'برج قدیمی')")
                db.execSQL("INSERT INTO units (id, buildingId) VALUES ('u-v9', 'bld-v9')")
                db.execSQL("INSERT INTO managers (id, buildingId) VALUES ('mgr-v9', 'bld-v9')")
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(callback)
                .build()
        )
        val db = helper.writableDatabase
        AppDatabase.MIGRATION_9_10.migrate(db)

        db.query("SELECT id, name, updatedAt, syncStatus FROM buildings WHERE id = 'bld-v9'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("برج قدیمی", cursor.getString(1))
            assertEquals(0L, cursor.getLong(2))
            assertEquals("PENDING_SYNC", cursor.getString(3))
        }
        db.query("SELECT id, syncStatus FROM managers WHERE id = 'mgr-v9'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("PENDING_SYNC", cursor.getString(1))
        }
        db.query("SELECT id, updatedAt, syncStatus FROM technician_notifications").use { cursor ->
            assertTrue(cursor.getColumnIndex("updatedAt") >= 0)
            assertTrue(cursor.getColumnIndex("syncStatus") >= 0)
        }
        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `structure and building mappers align with firestore schema without id key`() {
        val building = BuildingEntity(
            id = "bld-sync-1",
            name = "ساختمان مهر",
            address = "تهران، ونک",
            totalUnits = 8,
            managerPhone = "09121234567",
            latitude = 35.7590,
            longitude = 51.4100,
            activeQrPayload = "BUILDING_INVITE|bld-sync-1|ساختمان مهر|TK|1|2|sig",
            qrGeneratedAt = 1_700_000_000L,
            qrExpiresAt = 1_700_086_400L,
            qrRelayToken = "TK"
        )
        val bCreate = FirestoreSyncMappers.mapBuildingToCreateMap(building, "uid-mgr-1")
        assertFalse(bCreate.containsKey("id"))
        assertEquals(35.7590, bCreate["latitude"])
        assertEquals(51.4100, bCreate["longitude"])
        assertEquals("TK", bCreate["qrRelayToken"])
        assertTrue(bCreate.containsKey("createdAt"))
        assertTrue(bCreate.containsKey("updatedAt"))

        val bUpdate = FirestoreSyncMappers.mapBuildingToUpdateMap(building, "uid-mgr-1", listOf("uid-mgr-1"), listOf("uid-mgr-1", "uid-res-1"))
        assertFalse(bUpdate.containsKey("createdAt"))
        assertTrue(bUpdate.containsKey("updatedAt"))

        val manager = ManagerEntity(
            id = "mgr-1",
            buildingId = "bld-sync-1",
            fullName = "مهندس باقری",
            phoneNumber = "09120009988",
            email = "mgr@test.ir",
            roleTitle = "مدیر ساختمان"
        )
        val mgrMap = StructureSyncMappers.mapManagerToCreateMap(manager, "bld-sync-1", "uid-mgr-1")
        assertFalse(mgrMap.containsKey("id"))
        assertEquals("bld-sync-1", mgrMap["buildingId"])
        assertEquals("مهندس باقری", mgrMap["fullName"])

        val rule = ChargeRuleEntity(
            id = "rule-1",
            buildingId = "bld-sync-1",
            calculationFormula = "COMPOSITE",
            baseAmount = 300_000L,
            ratePerSqm = 5_000L,
            ratePerPerson = 50_000L
        )
        val ruleMap = StructureSyncMappers.mapChargeRuleToCreateMap(rule, "bld-sync-1", "uid-mgr-1")
        assertEquals("COMPOSITE", ruleMap["calculationFormula"])
        assertEquals(300_000L, ruleMap["baseAmount"])

        val period = FinancialPeriodEntity(
            id = "fp-1",
            buildingId = "bld-sync-1",
            periodName = "فروردین ۱۴۰۵",
            status = "Open"
        )
        val fpMap = StructureSyncMappers.mapFinancialPeriodToCreateMap(period, "bld-sync-1", "uid-mgr-1")
        assertEquals("Open", fpMap["status"])
        assertEquals("فروردین ۱۴۰۵", fpMap["periodName"])

        val notif = TechnicianNotificationEntity(
            id = "tn-1",
            buildingId = "bld-sync-1",
            technicianId = "tech-1",
            orderId = "ord-1",
            orderCode = "ORD-101",
            orderTitle = "سرویس آسانسور",
            serviceCategory = RepairServiceCategory.ELEVATOR,
            urgency = RepairUrgency.HIGH,
            scope = RepairOrderScope.COMMON_AREA,
            unitNumber = 1,
            status = TechnicianOfferStatus.PENDING
        )
        val tnMap = StructureSyncMappers.mapNotificationToCreateMap(notif, "bld-sync-1", "uid-mgr-1")
        assertEquals("ORD-101", tnMap["orderCode"])
        assertEquals(TechnicianOfferStatus.PENDING, tnMap["status"])
        assertEquals(1, tnMap["unitNumber"])
    }

    @Test
    fun `repository unifies syncManager cloudService with DefaultRoomFirestoreSyncService and degrades offline safely`() = runTest {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.buildingDao()
            val relay = StoreAndForwardRelay()
            val authPrefs = AuthPreferences(context)
            val repository = BuildingRepository(dao = dao, relay = relay, authPreferences = authPrefs)

            assertTrue(repository.firestoreSyncService is DefaultRoomFirestoreSyncService)
            assertSame(repository.firestoreSyncService, repository.syncManager.cloudService)

            dao.insertOrUpdateBuilding(
                BuildingEntity(
                    id = "bld-offline-1",
                    name = "ساختمان آفلاین",
                    address = "تهران",
                    totalUnits = 2,
                    managerPhone = "09121112233"
                )
            )
            val syncResult = repository.performFirestoreSync()
            assertFalse(syncResult.success)
            assertNotNull(syncResult.message)
            val auditLogs = dao.getAuditLogsFlow().first()
            assertTrue(auditLogs.any { it.actionType == "FIRESTORE_SYNC" })
        } finally {
            db.close()
        }
    }
}
