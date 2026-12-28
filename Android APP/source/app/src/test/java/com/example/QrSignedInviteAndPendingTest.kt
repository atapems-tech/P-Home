package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.AppDatabase
import com.example.data.model.BuildingConfigEntity
import com.example.data.model.BuildingEntity
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.UnitEntity
import com.example.data.model.VisitorLogEntity
import com.example.data.repository.BuildingRepository
import com.example.data.security.AuthPreferences
import com.example.data.sync.DefaultCloudBuildingService
import com.example.data.sync.FirestoreSyncSummary
import com.example.data.sync.InviteQrSecurityCodec
import com.example.data.sync.RoomFirestoreSyncService
import com.example.data.sync.StoreAndForwardRelay
import com.example.data.sync.SyncManager
import com.example.ui.components.isMembershipRestricted
import com.example.ui.components.isPendingApproval
import com.example.ui.viewmodel.BuildingViewModel
import com.example.ui.viewmodel.UserRole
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class QrSignedInviteAndPendingTest {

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
    fun `hmac signed invite links and qr payloads reject tampered fields and unsigned links`() {
        val now = System.currentTimeMillis()
        val expires = now + StoreAndForwardRelay.ONE_DAY_MILLIS
        val buildingId = "bld-signed-77"
        val buildingName = "برج فردوس"
        val token = InviteQrSecurityCodec.generateUniqueInviteToken(buildingId)

        val qrPayload = InviteQrSecurityCodec.generateInvitationQr(buildingId, buildingName, token)
        val deepLink = InviteQrSecurityCodec.buildInviteDeepLink(buildingId, buildingName, token, now, expires)
        val webLink = InviteQrSecurityCodec.buildShareableInviteUrl(buildingId, buildingName, token, now, expires)

        assertTrue(InviteQrSecurityCodec.parseInvitationQr(qrPayload).isValid)
        assertTrue(InviteQrSecurityCodec.parseInvitationQr(deepLink).isValid)
        assertTrue(InviteQrSecurityCodec.parseInvitationQr(webLink).isValid)

        // Tamper buildingId, expiry, and signature in URI and payload
        val tamperedBuilding = deepLink.replace(buildingId, "bld-evil-99")
        val tamperedExpiry = deepLink.replace("e=$expires", "e=${expires + 99999L}")
        val tamperedSig = webLink.dropLast(4) + "0000"
        val unsignedPayload = "BUILDING_INVITE|$buildingId|$buildingName|$token|$expires"

        assertFalse(InviteQrSecurityCodec.parseInvitationQr(tamperedBuilding).isValid)
        assertFalse(InviteQrSecurityCodec.parseInvitationQr(tamperedExpiry).isValid)
        assertFalse(InviteQrSecurityCodec.parseInvitationQr(tamperedSig).isValid)
        assertFalse(InviteQrSecurityCodec.parseInvitationQr(unsignedPayload).isValid)
    }

    @Test
    fun `qr join blocks active occupied unit allows placeholder sets pending and restricts actions until manager approval`() = runTest {
        val dao = database.buildingDao()
        val buildingId = "bld-pending-101"
        dao.insertOrUpdateBuilding(
            BuildingEntity(
                id = buildingId,
                name = "برج سپیده",
                address = "تهران",
                totalUnits = 6,
                managerPhone = "09120001111"
            )
        )
        dao.insertOrUpdateBuildingConfig(
            BuildingConfigEntity(
                id = "primary_building",
                domainBuildingId = buildingId,
                buildingName = "برج سپیده",
                totalUnits = 6
            )
        )
        // Unit 1 is occupied & Active -> must not be hijacked via QR
        dao.insertUnit(
            UnitEntity(
                id = "${buildingId}_unit_1",
                buildingId = buildingId,
                unitNumber = 1,
                residentName = "ساکن فعلی",
                residentPhone = "09121111111",
                areaSqm = 100.0,
                membershipStatus = "Active"
            )
        )
        // Unit 2 is an unoccupied placeholder -> QR join can claim it as Pending
        dao.insertUnit(
            UnitEntity(
                id = "${buildingId}_unit_2",
                buildingId = buildingId,
                unitNumber = 2,
                residentName = "واحد 2 (ثبت نشده)",
                residentPhone = "-",
                areaSqm = 95.0,
                membershipStatus = "Active"
            )
        )

        authPreferences.setManagerPassword("MgrPass77")
        val viewModel = BuildingViewModel(repository, allowUserSwitchingInSession = false)
        viewModel.loginLocally(UserRole.MANAGER, "", "MgrPass77")
        val qrState = viewModel.getOrGenerateManagerQr(forceRegenerate = true, validDays = 2)

        // In production mode while logged in as Manager, deep link does not hijack session
        viewModel.handleInviteDeepLink(qrState.inviteLink)
        assertEquals(UserRole.MANAGER, viewModel.currentRole.value)
        assertNull(viewModel.pendingInviteInput.value)

        viewModel.logout()
        // While logged out, valid deep link queues invite cleanly
        viewModel.handleInviteDeepLink(qrState.inviteLink)
        assertEquals(qrState.inviteLink, viewModel.pendingInviteInput.value)

        // Attempt to overwrite already-occupied Active Unit 1 -> blocked
        viewModel.processResidentFirstLoginWithQr(qrState.payload, 1, "متقاضی جدید", "09129998877")
        testScheduler.advanceUntilIdle()
        assertEquals("ساکن فعلی", dao.getUnitByNumber(1)?.residentName)

        // Claiming placeholder Unit 2 succeeds with Pending status
        viewModel.processResidentFirstLoginWithQr(qrState.payload, 2, "مریم امینی", "09123334455")
        testScheduler.advanceUntilIdle()
        val unit2After = dao.getUnitByNumber(2)!!
        assertEquals("مریم امینی", unit2After.residentName)
        assertEquals("Pending", unit2After.membershipStatus)
        assertTrue(unit2After.isPendingApproval())
        assertTrue(unit2After.isMembershipRestricted())

        // Claiming brand-new Unit 5 creates standardized ID, Pending unit, and ResidentInfoEntity
        viewModel.processResidentFirstLoginWithQr(qrState.payload, 5, "حسین نادری", "09125556677")
        testScheduler.advanceUntilIdle()
        val unit5 = dao.getUnitByNumber(5)!!
        assertEquals("${buildingId}_unit_5", unit5.id)
        assertEquals("Pending", unit5.membershipStatus)
        assertTrue(unit5.isMembershipRestricted())
        val cachedResidents = database.residentDao().getCachedResidentsByUnitFlow(unit5.id).first()
        assertTrue(cachedResidents.any { it.fullName == "حسین نادری" && it.phoneNumber == "09125556677" })

        val collectorJob = backgroundScope.launch(testDispatcher) {
            viewModel.units.collect {}
        }
        val unitCollectorJob = backgroundScope.launch(testDispatcher) {
            viewModel.currentResidentUnit.collect {}
        }

        // While Unit 5 is Pending, Resident actions are blocked by RBAC guard
        authPreferences.setResidentPassword(unit5.id, "ResPass55")
        viewModel.loginLocally(UserRole.RESIDENT, unit5.id, "ResPass55")
        testScheduler.advanceUntilIdle()

        viewModel.submitResidentPayment(600_000L, "TRK-55", "۱۴۰۵/۰۱/۱۵", "تلاش در وضعیت انتظار")
        assertTrue(viewModel.userMessage.value.orEmpty().contains("انتظار تأیید"))
        viewModel.submitResidentTicket("خرابی کلید", "برق", "توضیحات", "NORMAL")
        viewModel.createRepairOrder(unit5.id, "PRIVATE_UNIT", "ELECTRICAL", "تعمیر پریز", "شرح", "صبح", "NORMAL")
        viewModel.generateVisitorAccessPass(5, "مهمان اول", "09120001122", "", "GUEST")
        testScheduler.advanceUntilIdle()

        assertTrue(dao.getAllPaymentsFlow().first().isEmpty())
        assertTrue(dao.getAllTicketsFlow().first().isEmpty())
        assertTrue(database.repairOrderDao().getAllRepairOrdersFlow().first().isEmpty())
        assertTrue(database.visitorLogDao().getAllVisitorLogsFlow().first().isEmpty())

        // Manager approves Unit 5 -> becomes Active and resident actions succeed
        viewModel.logout()
        viewModel.loginLocally(UserRole.MANAGER, "", "MgrPass77")
        viewModel.approveMembership(unit5.id, 5, unit5.residentName)
        testScheduler.advanceUntilIdle()

        val approvedUnit5 = dao.getUnitByNumber(5)!!
        assertEquals("Active", approvedUnit5.membershipStatus)
        assertFalse(approvedUnit5.isMembershipRestricted())

        viewModel.logout()
        viewModel.loginLocally(UserRole.RESIDENT, unit5.id, "ResPass55")
        testScheduler.advanceUntilIdle()
        viewModel.submitResidentPayment(600_000L, "TRK-55-OK", "۱۴۰۵/۰۱/۱۵", "پرداخت پس از تایید")
        testScheduler.advanceUntilIdle()
        assertEquals(1, dao.getAllPaymentsFlow().first().size)

        collectorJob.cancel()
        unitCollectorJob.cancel()
    }
}
