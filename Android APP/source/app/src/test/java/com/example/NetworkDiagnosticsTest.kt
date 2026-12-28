package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.dao.BuildingDao
import com.example.data.dao.VisitorLogDao
import com.example.data.database.AppDatabase
import com.example.data.model.BuildingEntity
import com.example.data.model.VisitorLogEntity
import com.example.data.security.AuthPreferences
import com.example.data.sync.DiagnosticCheckStatus
import com.example.data.sync.NetworkDiagnosticsEngine
import com.example.data.sync.StoreAndForwardRelay
import com.example.data.sync.SyncErrorParser
import kotlinx.coroutines.test.runTest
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
class NetworkDiagnosticsTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var buildingDao: BuildingDao
    private lateinit var visitorLogDao: VisitorLogDao
    private lateinit var authPreferences: AuthPreferences
    private lateinit var relay: StoreAndForwardRelay

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("building_auth_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        authPreferences = AuthPreferences(context)
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        buildingDao = database.buildingDao()
        visitorLogDao = database.visitorLogDao()
        relay = StoreAndForwardRelay()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun testSyncErrorParserParsesStructuredJsonErrorsAcrossCodesAndPaths() {
        val permissionJson = """
            {"error":"Missing or insufficient permissions.","firestoreCode":"PERMISSION_DENIED","operationType":"write","path":"buildings/bld_1/payments"}
        """.trimIndent()
        val parsedPermission = SyncErrorParser.parse(permissionJson)
        assertEquals("PERMISSION_DENIED", parsedPermission.code)
        assertEquals("فیش‌های پرداختی", parsedPermission.collectionLabel)
        assertEquals("ارسال / ذخیره", parsedPermission.operation)
        assertTrue(parsedPermission.userFriendlyTitle.contains("فیش‌های پرداختی"))
        assertTrue(parsedPermission.remediationAction.contains("مدیر"))

        val unavailableJson = """
            {"error":"Unable to resolve host firestore.googleapis.com","firestoreCode":"UNAVAILABLE","operationType":"list","path":"buildings/bld_1/units"}
        """.trimIndent()
        val parsedUnavailable = SyncErrorParser.parse(unavailableJson)
        assertEquals("UNAVAILABLE", parsedUnavailable.code)
        assertEquals("واحدهای ساختمان", parsedUnavailable.collectionLabel)
        assertEquals("دریافت از سرور", parsedUnavailable.operation)

        val notFoundJson = """
            {"error":"Document not found","firestoreCode":"NOT_FOUND","operationType":"get","path":"buildings/bld_1/tickets"}
        """.trimIndent()
        val parsedNotFound = SyncErrorParser.parse(notFoundJson)
        assertEquals("NOT_FOUND", parsedNotFound.code)
        assertEquals("تیکت‌ها و خرابی‌ها", parsedNotFound.collectionLabel)

        val timeoutJson = """
            {"error":"Deadline exceeded after 10s","firestoreCode":"DEADLINE_EXCEEDED","operationType":"read","path":"buildings/bld_1/expenses"}
        """.trimIndent()
        val parsedTimeout = SyncErrorParser.parse(timeoutJson)
        assertEquals("DEADLINE_EXCEEDED", parsedTimeout.code)
        assertEquals("اسناد هزینه", parsedTimeout.collectionLabel)
    }

    @Test
    fun testSyncErrorParserHandlesPlainNonJsonStrings() {
        val networkPlain = SyncErrorParser.parse("java.net.UnknownHostException: Network is unreachable")
        assertEquals("UNAVAILABLE", networkPlain.code)
        assertEquals("عمومی", networkPlain.path)

        val unauthPlain = SyncErrorParser.parse("UNAUTHENTICATED: User token expired")
        assertEquals("UNAUTHENTICATED", unauthPlain.code)

        val genericPlain = SyncErrorParser.parse("خطای غیرمنتظره داخلی")
        assertEquals("SYNC_ERROR", genericPlain.code)
        assertEquals("خطای غیرمنتظره داخلی", genericPlain.userFriendlyCause)

        val html403Plain = SyncErrorParser.parse(
            "An internal error has occurred. [ Json conversion failed! Failed to parse error for string [<!DOCTYPE html><title>Error 403 (Forbidden)!!1</title>/identitytoolkit/v3/relyingparty/verifyAssertion] ]"
        )
        assertEquals("FORBIDDEN_403", html403Plain.code)
        assertFalse(html403Plain.userFriendlyCause.contains("<html", ignoreCase = true))
        assertTrue(html403Plain.remediationAction.contains("VPN"))
    }

    @Test
    fun testInspectDeviceConnectivityReturnsSnapshotSafely() {
        val snapshot = NetworkDiagnosticsEngine.inspectDeviceConnectivity(context)
        assertNotNull(snapshot)
        assertTrue(snapshot.transportLabel.isNotBlank())
    }

    @Test
    fun testRunFullDiagnosticsReportsOfflineRelayPendingDraftAndShareableSummary() = runTest {
        buildingDao.insertOrUpdateBuilding(
            BuildingEntity(
                id = "bld_diag_1",
                name = "برج آسمان",
                address = "تهران، سعادت‌آباد",
                totalUnits = 8,
                totalFloors = 4,
                totalAreaSqm = 900.0,
                managerName = "مهندس نادری",
                managerPhone = "09121112233"
            )
        )
        visitorLogDao.insertVisitorLog(
            VisitorLogEntity(
                id = "vis_unsynced_1",
                buildingId = "bld_diag_1",
                unitId = "u1",
                unitNumber = 1,
                visitorName = "تعمیرکار آسانسور",
                hostResidentName = "ساکن ۱",
                isSyncedWithServer = false
            )
        )
        relay.setManagerOnline(false)
        authPreferences.savePendingCloudJoinRequest(
            buildingId = "bld_diag_1",
            inviteToken = "tok_123",
            residentName = "مهدی کریمی",
            residentPhone = "09123334455",
            unitNumber = 3,
            unitId = "bld_diag_1_unit_3",
            requestedRole = "RESIDENT"
        )

        val rawError = """{"error":"PERMISSION_DENIED","firestoreCode":"PERMISSION_DENIED","operationType":"get","path":"buildings/bld_diag_1/announcements"}"""
        val report = NetworkDiagnosticsEngine.runFullDiagnostics(
            context = context,
            buildingId = "bld_diag_1",
            firestore = null,
            buildingDao = buildingDao,
            visitorLogDao = visitorLogDao,
            relay = relay,
            authPreferences = authPreferences,
            uidOverride = null,
            existingErrors = listOf(rawError)
        )

        assertFalse(report.overallHealthy)
        assertFalse(report.localRelayOnline)
        assertEquals(1, report.unsyncedLocalRecords)
        assertFalse(report.cloudAuthSignedIn)

        val relayCheck = report.checks.find { it.id == "local_relay" }
        assertEquals(DiagnosticCheckStatus.WARNING, relayCheck?.status)
        assertTrue(relayCheck?.detail?.contains("آفلاین") == true)

        val authCheck = report.checks.find { it.id == "firebase_auth" }
        assertEquals(DiagnosticCheckStatus.FAILED, authCheck?.status)

        val draftCheck = report.checks.find { it.id == "pending_join_draft" }
        assertNotNull(draftCheck)
        assertEquals(DiagnosticCheckStatus.WARNING, draftCheck?.status)
        assertTrue(draftCheck?.detail?.contains("3") == true)

        assertEquals(1, report.parsedSyncErrors.size)
        assertEquals("اطلاعیه‌ها", report.parsedSyncErrors.first().collectionLabel)

        val formatted = NetworkDiagnosticsEngine.formatShareableReport(report, "برج آسمان")
        assertTrue(formatted.contains("برج آسمان"))
        assertTrue(formatted.contains("PERMISSION_DENIED"))
        assertTrue(formatted.contains("اطلاعیه‌ها"))
    }
}
