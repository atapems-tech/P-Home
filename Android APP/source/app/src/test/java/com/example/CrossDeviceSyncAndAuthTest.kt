package com.example

import android.content.Context
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.dao.BuildingDao
import com.example.data.database.AppDatabase
import com.example.data.model.AnnouncementEntity
import com.example.data.model.BuildingConfigEntity
import com.example.data.model.BuildingEntity
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.UnitEntity
import com.example.data.repository.CrossDeviceRepositoryDelegate
import com.example.data.repository.FirestoreBuildingRepository
import com.example.data.security.AuthPreferences
import com.example.data.security.FirebaseAuthManager
import com.example.data.sync.BuildingAclScope
import com.example.data.sync.CloudBuildingDiscoveryHelper
import com.example.data.sync.CloudJoinRequestHelper
import com.example.data.sync.CloudJoinRequestItem
import com.example.data.sync.FirestoreSyncMappers
import com.example.data.sync.RoomFirestoreSyncService
import com.example.util.ManagerNotificationHelper
import kotlinx.coroutines.test.runTest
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
@Config(manifest = Config.NONE)
class CrossDeviceSyncAndAuthTest {

    private lateinit var context: Context
    private lateinit var authPreferences: AuthPreferences
    private lateinit var database: AppDatabase
    private lateinit var buildingDao: BuildingDao

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        if (com.google.firebase.FirebaseApp.getApps(context).isEmpty()) {
            com.google.firebase.FirebaseApp.initializeApp(
                context,
                com.google.firebase.FirebaseOptions.Builder()
                    .setProjectId("parmis-test-project")
                    .setApplicationId("1:123456789:android:abcdef123456")
                    .setApiKey("AIzaSyDummyTestKeyForRobolectric000")
                    .build()
            )
        }
        authPreferences = AuthPreferences(context)
        context.getSharedPreferences("building_manager_auth_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("building_auth_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        buildingDao = database.buildingDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun testGoogleSignInErrorMappingCoversCommonDeviceAndNetworkFailures() {
        val networkMsg = FirebaseAuthManager.mapGoogleSignInError(IllegalStateException("network_request_failed"))
        assertTrue(networkMsg.contains("اینترنت"))

        val devErrorMsg = FirebaseAuthManager.mapGoogleSignInError(IllegalStateException("10: DEVELOPER_ERROR sha-1 mismatch"))
        assertTrue(devErrorMsg.contains("امضای برنامه"))

        val noCredMsg = FirebaseAuthManager.mapGoogleSignInError(NoCredentialException("No credential available"))
        assertTrue(noCredMsg.contains("Gmail"))

        val unsupportedMsg = FirebaseAuthManager.mapGoogleSignInError(GetCredentialUnsupportedException("Unsupported"))
        assertTrue(unsupportedMsg.contains("Credential Manager"))

        val fallbackMsg = FirebaseAuthManager.mapGoogleSignInError(RuntimeException(""))
        assertTrue(fallbackMsg.contains("ورود محلی"))

        val html403Payload = """
            An internal error has occurred. [ Json conversion failed! Failed to parse error for string [<!DOCTYPE html><html lang=en><title>Error 403 (Forbidden)!!1</title><p><b>403.</b> That's an error.<p>Your client does not have permission to get URL <code>/identitytoolkit/v3/relyingparty/verifyAssertion</code> from this server.] ]
        """.trimIndent()
        val html403Mapped = FirebaseAuthManager.mapGoogleSignInError(
            com.google.firebase.FirebaseException(html403Payload)
        )
        assertFalse(html403Mapped.contains("<html", ignoreCase = true))
        assertFalse(html403Mapped.contains("<!doctype", ignoreCase = true))
        assertFalse(html403Mapped.contains("Json conversion failed", ignoreCase = true))
        assertTrue(html403Mapped.contains("۴۰۳"))
        assertTrue(html403Mapped.contains("VPN"))

        val authInternal403Mapped = FirebaseAuthManager.mapGoogleSignInError(
            com.google.firebase.auth.FirebaseAuthException("ERROR_INTERNAL_ERROR", html403Payload)
        )
        assertFalse(authInternal403Mapped.contains("<html", ignoreCase = true))
        assertTrue(authInternal403Mapped.contains("۴۰۳"))
    }

    @Test
    fun testHydrateLocalBuildingFromRemotePopulatesBuildingConfigAndChargeRule() = runTest {
        assertFalse(authPreferences.isBuildingSetupCompleted())

        val remoteBuilding = BuildingEntity(
            id = "bld_cloud_777",
            name = "ساختمان مهرگان",
            address = "تهران، ونک، خیابان ملاصدرا",
            totalUnits = 12,
            totalAreaSqm = 1350.0,
            managerPhone = "09121234567",
            managerName = "مهندس رضایی",
            totalFloors = 6,
            chargeCalculationType = "COMPOSITE",
            baseCharge = 450000L,
            ratePerSqm = 12000L,
            ratePerPerson = 50000L,
            activeQrPayload = "parmishome://invite?b=bld_cloud_777",
            qrExpiresAt = System.currentTimeMillis() + 86_400_000L,
            qrRelayToken = "relay_tok_abc"
        )

        CloudBuildingDiscoveryHelper.hydrateLocalBuildingFromRemote(
            buildingDao = buildingDao,
            authPreferences = authPreferences,
            remoteBuilding = remoteBuilding
        )

        assertTrue(authPreferences.isBuildingSetupCompleted())
        val savedBuilding = buildingDao.getPrimaryBuilding()
        assertNotNull(savedBuilding)
        assertEquals("bld_cloud_777", savedBuilding?.id)
        assertEquals("ساختمان مهرگان", savedBuilding?.name)
        assertEquals("relay_tok_abc", savedBuilding?.qrRelayToken)

        val savedConfig = buildingDao.getBuildingConfig()
        assertNotNull(savedConfig)
        assertEquals("bld_cloud_777", savedConfig?.domainBuildingId)
        assertEquals("COMPOSITE", savedConfig?.chargeCalculationType)

        val savedRule = buildingDao.getChargeRuleForBuilding("bld_cloud_777")
        assertNotNull(savedRule)
        assertEquals(450000L, savedRule?.baseAmount)
        assertEquals(12000L, savedRule?.ratePerSqm)
    }

    @Test
    fun testAuthPreferencesPendingJoinDraftAndApplicantUidMappings() {
        authPreferences.savePendingCloudJoinRequest(
            buildingId = "bld_900",
            inviteToken = "tok_999",
            residentName = "سارا محمدی",
            residentPhone = "09125550011",
            unitNumber = 5,
            unitId = "bld_900_unit_5",
            requestedRole = "RESIDENT"
        )

        val restored = authPreferences.getPendingCloudJoinRequest()
        assertNotNull(restored)
        assertEquals("bld_900", restored?.buildingId)
        assertEquals("tok_999", restored?.inviteToken)
        assertEquals(5, restored?.unitNumber)

        authPreferences.clearPendingCloudJoinRequest()
        assertNull(authPreferences.getPendingCloudJoinRequest())

        authPreferences.saveJoinRequestApplicantUid("bld_900_unit_5", "uid_resident_phone2")
        assertEquals("uid_resident_phone2", authPreferences.getJoinRequestApplicantUid("bld_900_unit_5"))
    }

    @Test
    fun testBuildingAclScopePropagatesToSharedSubcollectionMaps() {
        val acl = BuildingAclScope(
            ownerId = "uid_manager_1",
            managerUids = listOf("uid_manager_1"),
            memberUids = listOf("uid_manager_1", "uid_resident_2", "uid_tech_3")
        )

        val unitMap = FirestoreSyncMappers.mapUnitToCreateMap(
            u = UnitEntity(id = "u1", buildingId = "b1", unitNumber = 2, residentName = "ساکن دوم", residentPhone = "09120000002", areaSqm = 95.0, personCount = 3),
            buildingId = "b1",
            uid = "uid_manager_1",
            acl = acl
        )
        assertEquals("uid_manager_1", unitMap["ownerId"])
        assertEquals(listOf("uid_manager_1", "uid_resident_2", "uid_tech_3"), unitMap["memberUids"])

        val resMap = FirestoreSyncMappers.mapResidentToCreateMap(
            r = ResidentInfoEntity(id = "r1", buildingId = "b1", unitId = "u1", unitNumber = 2, fullName = "ساکن دوم", phoneNumber = "09120000002", residencyType = "OWNER"),
            buildingId = "b1",
            uid = "uid_manager_1",
            acl = acl
        )
        assertEquals(acl.memberUids, resMap["memberUids"])

        val payMap = FirestoreSyncMappers.mapPaymentToCreateMap(
            p = PaymentReceiptEntity(id = "p1", buildingId = "b1", unitId = "u1", unitNumber = 2, residentName = "ساکن دوم", amount = 850000L, trackingNumber = "TRK-11", dateTime = "1405/01/15", status = "Pending"),
            buildingId = "b1",
            uid = "uid_resident_2",
            acl = acl
        )
        assertEquals("uid_manager_1", payMap["ownerId"])
        assertEquals(acl.memberUids, payMap["memberUids"])

        val ticketMap = FirestoreSyncMappers.mapTicketToCreateMap(
            t = MaintenanceTicketEntity(id = "t1", buildingId = "b1", unitId = "u1", unitNumber = 2, residentName = "ساکن دوم", title = "نشتی لوله", category = "لوله‌کشی", description = "طبقه دوم", priority = "HIGH", createdDate = "1405/01/15", status = "Submitted"),
            buildingId = "b1",
            uid = "uid_resident_2",
            acl = acl
        )
        assertEquals(acl.memberUids, ticketMap["memberUids"])

        val annMap = FirestoreSyncMappers.mapAnnouncementToCreateMap(
            a = AnnouncementEntity(id = "a1", buildingId = "b1", title = "جلسه ساختمان", content = "ساعت ۲۰", publishDate = "1405/01/15", priority = "NORMAL"),
            buildingId = "b1",
            uid = "uid_manager_1",
            acl = acl
        )
        assertEquals(acl.memberUids, annMap["memberUids"])
    }

    @Test
    fun testCrossDeviceDelegateLocalJoinWritesDoNotRequireCloudWrites() = runTest {
        val dummySyncService = object : RoomFirestoreSyncService {
            override suspend fun performFullSync(buildingId: String) = throw UnsupportedOperationException()
            override suspend fun syncResidents(buildingId: String) = 0 to 0
            override suspend fun syncVisitorLogs(buildingId: String) = 0 to 0
            override suspend fun syncUnits(buildingId: String) = 0
            override suspend fun syncPayments(buildingId: String) = 0
            override suspend fun syncExpenses(buildingId: String) = 0
            override suspend fun syncTickets(buildingId: String) = 0
            override suspend fun syncAnnouncements(buildingId: String) = 0
            override suspend fun syncBuildingInfo(buildingId: String) = true
            override fun observeFirestoreResidents(buildingId: String) = kotlinx.coroutines.flow.emptyFlow<List<ResidentInfoEntity>>()
            override fun observeFirestoreVisitorLogs(buildingId: String) = kotlinx.coroutines.flow.emptyFlow<List<com.example.data.model.VisitorLogEntity>>()
        }
        val delegate = CrossDeviceRepositoryDelegate(
            dao = buildingDao,
            firestoreSyncService = dummySyncService,
            firestoreBuildingRepo = FirestoreBuildingRepository(context),
            firebaseAuthManager = FirebaseAuthManager(context)
        )

        val joinedConfig = BuildingConfigEntity(
            id = "primary_building",
            domainBuildingId = "bld_join_55",
            buildingName = "برج سپهر",
            address = "شیراز",
            totalUnits = 10,
            managerPhone = "09171112233"
        )
        delegate.saveJoinedBuildingLocalOnly(joinedConfig)
        assertEquals("برج سپهر", buildingDao.getPrimaryBuilding()?.name)

        val pendingUnit = UnitEntity(
            id = "bld_join_55_unit_4",
            buildingId = "bld_join_55",
            unitNumber = 4,
            residentName = "مریم کریمی",
            residentPhone = "09179998877",
            areaSqm = 100.0,
            personCount = 2,
            membershipStatus = "Pending"
        )
        delegate.upsertJoinedUnitLocalOnly(pendingUnit)
        val savedUnit = buildingDao.getUnitById("bld_join_55_unit_4")
        assertNotNull(savedUnit)
        assertEquals("Pending", savedUnit?.membershipStatus)
        assertEquals(4, savedUnit?.unitNumber)
    }

    @Test
    fun testApplyJoinRequestsTransitionsPlaceholderAndHandlesRejectionWithoutRevertingApproved() = runTest {
        val bldId = "bld_parmis_1"
        val now = System.currentTimeMillis()
        // Pre-existing placeholder unit 4 (default status Active, blank resident name)
        val placeholderUnit4 = UnitEntity(
            id = "${bldId}_unit_4",
            buildingId = bldId,
            unitNumber = 4,
            residentName = "",
            residentPhone = "",
            areaSqm = 110.0,
            membershipStatus = "Active",
            updatedAt = now - 60_000L,
            syncStatus = "SYNCED"
        )
        // Already-approved unit 2 for uid_approved_2
        val approvedUnit2 = UnitEntity(
            id = "${bldId}_unit_2",
            buildingId = bldId,
            unitNumber = 2,
            residentName = "حسین رضایی",
            residentPhone = "09121112233",
            areaSqm = 100.0,
            membershipStatus = "Active",
            updatedAt = now,
            syncStatus = "SYNCED"
        )
        buildingDao.insertUnits(listOf(placeholderUnit4, approvedUnit2))
        authPreferences.saveJoinRequestApplicantUid(approvedUnit2.id, "uid_approved_2")

        val requests = listOf(
            CloudJoinRequestItem(
                userId = "uid_res_4",
                buildingId = bldId,
                inviteToken = "tok_12345678",
                residentName = "سارا احمدی",
                residentPhone = "09129998877",
                unitNumber = 4,
                requestedRole = "RESIDENT",
                status = "PENDING",
                unitId = "",
                updatedAtMs = now + 5_000L
            ),
            CloudJoinRequestItem(
                userId = "uid_res_6",
                buildingId = bldId,
                inviteToken = "tok_12345678",
                residentName = "مهدی کریمی",
                residentPhone = "09127776655",
                unitNumber = 6,
                requestedRole = "RESIDENT",
                status = "PENDING",
                unitId = "",
                updatedAtMs = now + 6_000L
            ),
            // Stale PENDING request for already-approved unit 2 must NOT revert unit 2 back to Pending
            CloudJoinRequestItem(
                userId = "uid_approved_2",
                buildingId = bldId,
                inviteToken = "tok_12345678",
                residentName = "حسین رضایی",
                residentPhone = "09121112233",
                unitNumber = 2,
                requestedRole = "RESIDENT",
                status = "PENDING",
                unitId = approvedUnit2.id,
                updatedAtMs = now - 10_000L
            )
        )

        val pendingCount = CloudJoinRequestHelper.applyJoinRequestsToLocalUnits(
            buildingDao = buildingDao,
            authPreferences = authPreferences,
            buildingId = bldId,
            requests = requests
        )

        assertEquals(2, pendingCount)

        val unit4 = buildingDao.getUnitById("${bldId}_unit_4")
        assertNotNull(unit4)
        assertEquals("Pending", unit4?.membershipStatus)
        assertEquals("سارا احمدی", unit4?.residentName)
        assertEquals("PENDING_SYNC", unit4?.syncStatus)
        assertEquals("uid_res_4", authPreferences.getJoinRequestApplicantUid("${bldId}_unit_4"))

        val unit6 = buildingDao.getUnitById("${bldId}_unit_6")
        assertNotNull(unit6)
        assertEquals("Pending", unit6?.membershipStatus)
        assertEquals("مهدی کریمی", unit6?.residentName)

        val unit2 = buildingDao.getUnitById(approvedUnit2.id)
        assertEquals("Active", unit2?.membershipStatus)

        // Track notification key for unit 4 then reject in cloud -> unit 4 becomes Suspended and key cleared
        val notifKey = ManagerNotificationHelper.buildPendingUnitNotificationKey(unit4!!)
        authPreferences.markPendingUnitNotified(notifKey)
        assertTrue(notifKey in authPreferences.getNotifiedPendingUnitKeys())

        CloudJoinRequestHelper.applyJoinRequestsToLocalUnits(
            buildingDao = buildingDao,
            authPreferences = authPreferences,
            buildingId = bldId,
            requests = listOf(
                CloudJoinRequestItem(
                    userId = "uid_res_4",
                    buildingId = bldId,
                    inviteToken = "tok_12345678",
                    residentName = "سارا احمدی",
                    residentPhone = "09129998877",
                    unitNumber = 4,
                    requestedRole = "RESIDENT",
                    status = "REJECTED",
                    unitId = unit4.id,
                    updatedAtMs = now + 20_000L
                )
            )
        )

        val rejectedUnit4 = buildingDao.getUnitById(unit4.id)
        assertEquals("Suspended", rejectedUnit4?.membershipStatus)
        assertEquals("SYNCED", rejectedUnit4?.syncStatus)
        assertFalse(notifKey in authPreferences.getNotifiedPendingUnitKeys())
    }
}
