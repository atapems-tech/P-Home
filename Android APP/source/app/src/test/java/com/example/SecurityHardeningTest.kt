package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.AppDatabase
import com.example.data.model.BuildingEntity
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.UnitEntity
import com.example.data.model.VisitorLogEntity
import com.example.data.repository.BuildingRepository
import com.example.data.security.AuthPreferences
import com.example.data.security.CryptoAndKeystoreHelper
import com.example.data.sync.DefaultCloudBuildingService
import com.example.data.sync.FirestoreSyncSummary
import com.example.data.sync.RoomFirestoreSyncService
import com.example.data.sync.StoreAndForwardRelay
import com.example.data.sync.SyncManager
import com.example.ui.viewmodel.AuthUiState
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
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
class SecurityHardeningTest {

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
    fun `passwords are stored as encrypted salted pbkdf2 hashes and legacy plaintext migrates cleanly`() {
        val rawPrefs = context.getSharedPreferences("building_manager_auth_prefs", Context.MODE_PRIVATE)
        authPreferences.setManagerPassword("SuperSecret99")

        val storedValue = rawPrefs.getString("manager_pass_hash_v2", null)
        assertNotNull(storedValue)
        assertNotEquals("SuperSecret99", storedValue)
        assertFalse(storedValue!!.contains("SuperSecret99"))

        val decrypted = CryptoAndKeystoreHelper.decryptSensitiveValue(context, storedValue)
        assertNotNull(decrypted)
        assertTrue(decrypted!!.startsWith("pbkdf2_v1$"))
        assertTrue(CryptoAndKeystoreHelper.verifyPasswordHash("SuperSecret99", decrypted))
        assertTrue(authPreferences.verifyManagerPassword("SuperSecret99"))
        assertFalse(authPreferences.verifyManagerPassword("WrongPass"))

        // Verify legacy plaintext entry migrates on first verification
        rawPrefs.edit()
            .remove("manager_pass_hash_v2")
            .putString("manager_password", "LegacyPass77")
            .commit()
        assertTrue(authPreferences.verifyManagerPassword("LegacyPass77"))
        assertNull(rawPrefs.getString("manager_password", null))
        assertNotNull(rawPrefs.getString("manager_pass_hash_v2", null))
    }

    @Test
    fun `manager default 1234 password is rejected and dedicated password setup is enforced`() = runTest {
        assertFalse(authPreferences.hasManagerPassword())
        assertFalse(authPreferences.verifyManagerPassword(AuthPreferences.DEFAULT_INITIAL_PASSWORD))

        val viewModel = BuildingViewModel(repository)

        // Attempting local Manager login with legacy default "1234" must be blocked
        viewModel.loginLocally(UserRole.MANAGER, "", AuthPreferences.DEFAULT_INITIAL_PASSWORD)
        assertFalse(viewModel.isLocallyAuthenticated.value)
        assertTrue(viewModel.authErrorMessage.value.orEmpty().contains("۱۲۳۴"))

        // Fresh Manager local setup without password transitions to ForceChangePassword
        viewModel.loginLocally(UserRole.MANAGER, "", "")
        assertFalse(viewModel.isLocallyAuthenticated.value)
        val state = viewModel.authState.value
        assertTrue(state is AuthUiState.ForceChangePassword)
        assertEquals(UserRole.MANAGER, (state as AuthUiState.ForceChangePassword).role)

        // Weak, default, or mismatched choices must be rejected
        assertFalse(viewModel.submitFirstTimePasswordChange(UserRole.MANAGER, "", "1234", "1234", false))
        assertFalse(viewModel.submitFirstTimePasswordChange(UserRole.MANAGER, "", "123", "123", false))
        assertFalse(viewModel.submitFirstTimePasswordChange(UserRole.MANAGER, "", "ValidPass1", "Different1", false))
        assertFalse(viewModel.isLocallyAuthenticated.value)

        // Valid strong password transitions to Authenticated
        assertTrue(viewModel.submitFirstTimePasswordChange(UserRole.MANAGER, "", "MgrStrong2026", "MgrStrong2026", true))
        assertTrue(viewModel.isLocallyAuthenticated.value)
        assertTrue(viewModel.authState.value is AuthUiState.Authenticated)
        assertTrue(authPreferences.hasManagerPassword())
        assertTrue(authPreferences.isManagerFirstLoginDone())
        assertTrue(authPreferences.verifyManagerPassword("MgrStrong2026"))
        assertFalse(authPreferences.verifyManagerPassword("1234"))
    }

    @Test
    fun `five failed local login attempts trigger temporary account lockout`() {
        authPreferences.setManagerPassword("ValidMgr99")
        val viewModel = BuildingViewModel(repository)
        val lockKey = authPreferences.lockoutKey(UserRole.MANAGER)

        repeat(AuthPreferences.MAX_FAILED_ATTEMPTS - 1) {
            viewModel.loginLocally(UserRole.MANAGER, "", "WrongPass")
            assertFalse(authPreferences.isLockedOut(lockKey))
        }

        // 5th failure locks the account
        viewModel.loginLocally(UserRole.MANAGER, "", "WrongPass")
        assertTrue(authPreferences.isLockedOut(lockKey))
        assertTrue(authPreferences.getRemainingLockoutSeconds(lockKey) > 0L)

        // Even the real password is blocked while locked out
        viewModel.loginLocally(UserRole.MANAGER, "", "ValidMgr99")
        assertFalse(viewModel.isLocallyAuthenticated.value)
        assertTrue(viewModel.authErrorMessage.value.orEmpty().contains("قفل"))
    }

    @Test
    fun `rbac blocks manager sensitive operations from resident and manager can reset unit password`() = runTest {
        val dao = database.buildingDao()
        val buildingId = "bld-rbac-01"
        dao.insertOrUpdateBuilding(
            BuildingEntity(
                id = buildingId,
                name = "برج پارس",
                address = "تهران",
                totalUnits = 4,
                managerPhone = "09120000000"
            )
        )
        val unit1 = UnitEntity(
            id = "${buildingId}_unit_1",
            buildingId = buildingId,
            unitNumber = 1,
            residentName = "سهراب کریمی",
            residentPhone = "09121112233",
            areaSqm = 100.0,
            membershipStatus = "Active"
        )
        dao.insertUnit(unit1)
        dao.insertPayment(
            PaymentReceiptEntity(
                id = "pay-rbac-1",
                buildingId = buildingId,
                unitId = unit1.id,
                unitNumber = 1,
                residentName = unit1.residentName,
                amount = 500_000L,
                trackingNumber = "998877",
                dateTime = "۱۴۰۵/۰۱/۱۰",
                status = "Pending"
            )
        )

        authPreferences.setManagerPassword("MgrPass88")
        authPreferences.setResidentPassword(unit1.id, "ResPass88")

        val viewModel = BuildingViewModel(repository, allowUserSwitchingInSession = false)
        viewModel.loginLocally(UserRole.RESIDENT, unit1.id, "ResPass88")
        testScheduler.advanceUntilIdle()
        assertEquals(UserRole.RESIDENT, viewModel.currentRole.value)

        // Attempt manager-only actions as Resident
        viewModel.saveBuildingSettings(
            name = "تغییر غیرمجاز",
            address = "آدرس جعلی",
            totalUnits = 10,
            totalAreaSqm = 1000.0,
            managerPhone = "0900",
            rules = "",
            calculationFormula = "FIXED",
            baseAmount = 1000L,
            ratePerSqm = 0L,
            ratePerPerson = 0L,
            billingCycle = "ماهانه"
        )
        viewModel.addExpense("هزینه جعلی", "OTHER", 200_000L, "۱۴۰۵/۰۱/۱۰", "", "", "")
        viewModel.approvePayment("pay-rbac-1")
        viewModel.issueCycleCharges("فروردین")
        viewModel.approveMembership(unit1.id, 1, unit1.residentName)
        viewModel.deleteUnit(unit1)
        viewModel.resetUnitLocalPassword(unit1)
        testScheduler.advanceUntilIdle()

        assertEquals("برج پارس", dao.getPrimaryBuilding()?.name)
        assertTrue(dao.getAllExpensesFlow().first().isEmpty())
        assertEquals("Pending", dao.getAllPaymentsFlow().first().first().status)
        assertNotNull(dao.getUnitById(unit1.id))
        assertTrue(authPreferences.isResidentFirstLoginDone(unit1.id))
        val auditLogs = dao.getAuditLogsFlow().first()
        assertTrue(auditLogs.count { it.actionType == "RBAC_ACCESS_DENIED" } >= 5)

        // Manager resets unit password -> unit reverts to mandatory first-login change state
        viewModel.logout()
        viewModel.loginLocally(UserRole.MANAGER, "", "MgrPass88")
        testScheduler.advanceUntilIdle()
        viewModel.resetUnitLocalPassword(unit1)
        testScheduler.advanceUntilIdle()

        assertFalse(authPreferences.isResidentFirstLoginDone(unit1.id))
        assertTrue(authPreferences.verifyResidentPassword(unit1.id, AuthPreferences.DEFAULT_INITIAL_PASSWORD))
        assertTrue(dao.getAuditLogsFlow().first().any { it.actionType == "UNIT_PASSWORD_RESET" })
    }

    @Test
    fun `random fallback encryption keys differ across clean installs and roundtrip cleanly`() {
        context.getSharedPreferences("parmis_crypto_meta", Context.MODE_PRIVATE).edit().clear().commit()
        val cipherInstall1 = CryptoAndKeystoreHelper.encryptSensitiveValue(context, "secret-payload-v1")
        assertNotEquals("secret-payload-v1", cipherInstall1)
        assertEquals("secret-payload-v1", CryptoAndKeystoreHelper.decryptSensitiveValue(context, cipherInstall1))

        // Simulate a fresh install by wiping crypto meta preferences; a new random fallback key must be generated
        context.getSharedPreferences("parmis_crypto_meta", Context.MODE_PRIVATE).edit().clear().commit()
        val cipherInstall2 = CryptoAndKeystoreHelper.encryptSensitiveValue(context, "secret-payload-v1")
        assertNotEquals(cipherInstall1, cipherInstall2)
        assertEquals("secret-payload-v1", CryptoAndKeystoreHelper.decryptSensitiveValue(context, cipherInstall2))
    }

    @Test
    fun `database schema migrations are explicitly defined for production safety`() {
        assertEquals(9, AppDatabase.MIGRATION_9_10.startVersion)
        assertEquals(10, AppDatabase.MIGRATION_9_10.endVersion)
        assertEquals(10, AppDatabase.MIGRATION_10_11.startVersion)
        assertEquals(11, AppDatabase.MIGRATION_10_11.endVersion)
        assertEquals(11, AppDatabase.MIGRATION_11_12.startVersion)
        assertEquals(12, AppDatabase.MIGRATION_11_12.endVersion)
    }
}
