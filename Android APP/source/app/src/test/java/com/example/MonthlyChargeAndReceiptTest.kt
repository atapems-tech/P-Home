package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.LayoutDirection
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
import com.example.data.sync.DefaultCloudBuildingService
import com.example.data.sync.FirestoreSyncSummary
import com.example.data.sync.RoomFirestoreSyncService
import com.example.data.sync.StoreAndForwardRelay
import com.example.data.sync.SyncManager
import com.example.ui.components.NewPaymentDialog
import com.example.ui.screens.ManagerMonthlyChargeTrackingPane
import com.example.ui.screens.ResidentPaymentsScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.util.MonthlyChargePaymentTracker
import com.example.util.PaymentMethodOption
import com.example.util.UnitChargePaymentStatus
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MonthlyChargeAndReceiptTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var syncScope: CoroutineScope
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
        val dao = database.buildingDao()
        val relay = StoreAndForwardRelay()
        repository = BuildingRepository(
            dao = dao,
            relay = relay,
            authPreferences = AuthPreferences(context),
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
    fun monthlyChargePaymentTrackerComputesUnitStatusesAndOverview() {
        val unitSettled = UnitEntity(
            id = "u1",
            buildingId = "b1",
            unitNumber = 1,
            floorNumber = 1,
            residentName = "سارا احمدی",
            residentPhone = "09121111111",
            areaSqm = 95.0,
            currentDebt = 0L,
            membershipStatus = "ACTIVE"
        )
        val unitPending = UnitEntity(
            id = "u2",
            buildingId = "b1",
            unitNumber = 2,
            floorNumber = 1,
            residentName = "علی رضایی",
            residentPhone = "09122222222",
            areaSqm = 100.0,
            currentDebt = 500_000L,
            membershipStatus = "ACTIVE"
        )
        val unitOverdue = UnitEntity(
            id = "u3",
            buildingId = "b1",
            unitNumber = 3,
            floorNumber = 2,
            residentName = "نگار کریمی",
            residentPhone = "09123333333",
            areaSqm = 110.0,
            currentDebt = 750_000L,
            membershipStatus = "ACTIVE"
        )

        val payments = listOf(
            PaymentReceiptEntity(
                id = "p1",
                buildingId = "b1",
                unitId = "u1",
                unitNumber = 1,
                residentName = "سارا احمدی",
                amount = 600_000L,
                trackingNumber = "TR-1001",
                dateTime = "1405/01/05",
                status = "Approved",
                paymentMethod = "CARD_TO_CARD"
            ),
            PaymentReceiptEntity(
                id = "p2",
                buildingId = "b1",
                unitId = "u2",
                unitNumber = 2,
                residentName = "علی رضایی",
                amount = 500_000L,
                trackingNumber = "TR-1002",
                dateTime = "1405/01/06",
                status = "Pending",
                paymentMethod = "SHABA_PAYA"
            )
        )

        val summaries = MonthlyChargePaymentTracker.buildUnitPaymentSummaries(
            units = listOf(unitOverdue, unitSettled, unitPending),
            payments = payments,
            monthlyChargeCalculator = { 600_000L }
        )
        assertEquals(listOf(1, 2, 3), summaries.map { it.unit.unitNumber })
        assertEquals(UnitChargePaymentStatus.SETTLED, summaries[0].status)
        assertEquals(UnitChargePaymentStatus.PENDING_VERIFICATION, summaries[1].status)
        assertEquals(UnitChargePaymentStatus.OVERDUE, summaries[2].status)

        val overview = MonthlyChargePaymentTracker.buildOverview(summaries)
        assertEquals(3, overview.totalActiveUnits)
        assertEquals(1, overview.settledUnitsCount)
        assertEquals(1, overview.pendingReviewUnitsCount)
        assertEquals(1, overview.unpaidUnitsCount)
        assertEquals(600_000L, overview.totalApprovedCollected)
        assertEquals(500_000L, overview.totalPendingAmount)
        assertEquals(1_250_000L, overview.totalOutstandingDebt)
        assertEquals("پایا / ساتنا (شبا)", PaymentMethodOption.labelFor("SHABA_PAYA"))
    }

    @Test
    fun repositorySubmitPaymentSupportsBankReceiptAutoApproveAndManagerNote() = runTest {
        val dao = database.buildingDao()
        dao.insertOrUpdateBuilding(
            BuildingEntity(
                id = "b1",
                name = "ساختمان پارمیس",
                address = "تهران، سعادت‌آباد",
                totalUnits = 10,
                managerPhone = "09120000001",
                managerName = "مهندس نادری"
            )
        )
        dao.insertUnit(
            UnitEntity(
                id = "u1",
                buildingId = "b1",
                unitNumber = 101,
                floorNumber = 1,
                residentName = "سارا احمدی",
                residentPhone = "09121111111",
                areaSqm = 105.0,
                currentDebt = 800_000L,
                membershipStatus = "ACTIVE"
            )
        )

        val overLongUri = "content://media/picker/" + "a".repeat(520)
        val managerPayment = repository.submitPaymentReceipt(
            buildingId = "b1",
            unitId = "u1",
            unitNumber = 101,
            residentName = "سارا احمدی",
            amount = 300_000L,
            paymentDate = "1405/01/10",
            trackingNumber = "MGR-901",
            note = "واریز پایا",
            receiptImageUrl = overLongUri,
            paymentMethod = "SHABA_PAYA",
            autoApprove = true,
            submittedByLabel = "مدیر ساختمان"
        )

        assertEquals("Approved", managerPayment.status)
        assertEquals("SHABA_PAYA", managerPayment.paymentMethod)
        assertEquals(480, managerPayment.receiptImageUrl.length)
        assertEquals(500_000L, dao.getUnitById("u1")?.currentDebt)

        val residentPayment = repository.submitPaymentReceipt(
            buildingId = "b1",
            unitId = "u1",
            unitNumber = 101,
            residentName = "سارا احمدی",
            amount = 500_000L,
            paymentDate = "1405/01/11",
            trackingNumber = "RES-902",
            note = "بقیه شارژ",
            receiptImageUrl = "content://media/picker/902",
            paymentMethod = "CARD_TO_CARD",
            autoApprove = false
        )
        assertEquals("Pending", residentPayment.status)

        repository.approvePaymentReceipt(residentPayment.id, "تطبیق با گردش بانک انجام شد")
        val updatedPayment = dao.getPaymentById(residentPayment.id)
        assertEquals("Approved", updatedPayment?.status)
        assertEquals("تطبیق با گردش بانک انجام شد", updatedPayment?.managerNote)
        assertEquals(0L, dao.getUnitById("u1")?.currentDebt)
    }

    @Test
    fun managerMonthlyChargeTrackingPaneFiltersAndTriggersReceiptActions() {
        val unit1 = UnitEntity(
            id = "u1",
            buildingId = "b1",
            unitNumber = 1,
            floorNumber = 1,
            residentName = "سارا احمدی",
            residentPhone = "09121111111",
            areaSqm = 90.0,
            currentDebt = 0L,
            membershipStatus = "ACTIVE"
        )
        val unit2 = UnitEntity(
            id = "u2",
            buildingId = "b1",
            unitNumber = 2,
            floorNumber = 1,
            residentName = "علی رضایی",
            residentPhone = "09122222222",
            areaSqm = 95.0,
            currentDebt = 450_000L,
            membershipStatus = "ACTIVE"
        )
        val pendingReceipt = PaymentReceiptEntity(
            id = "p2",
            buildingId = "b1",
            unitId = "u2",
            unitNumber = 2,
            residentName = "علی رضایی",
            amount = 450_000L,
            trackingNumber = "TR-222",
            dateTime = "1405/01/12",
            status = "Pending",
            paymentMethod = "CARD_TO_CARD"
        )
        var recordedUnitId: String? = "UNSET"
        var reviewedId: String? = null

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    ManagerMonthlyChargeTrackingPane(
                        units = listOf(unit1, unit2),
                        payments = listOf(pendingReceipt),
                        calculateMonthlyCharge = { 450_000L },
                        formatCurrency = { "%,d تومان".format(it) },
                        onRecordReceiptForUnit = { recordedUnitId = it },
                        onReviewPayment = { reviewedId = it.id }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("manager_charge_collection_overview_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("manager_charge_tracking_list")
            .performScrollToNode(hasTestTag("unit_charge_status_card_1"))
        composeTestRule.onNodeWithTag("unit_charge_status_card_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("manager_charge_tracking_list")
            .performScrollToNode(hasTestTag("unit_charge_status_card_2"))
        composeTestRule.onNodeWithTag("unit_charge_status_card_2").assertIsDisplayed()

        composeTestRule.onNodeWithTag("manager_charge_tracking_list")
            .performScrollToNode(hasTestTag("filter_charge_tracking_settled"))
        composeTestRule.onNodeWithTag("filter_charge_tracking_settled").performClick()
        composeTestRule.onNodeWithTag("manager_charge_tracking_list")
            .performScrollToNode(hasTestTag("unit_charge_status_card_1"))
        composeTestRule.onNodeWithTag("unit_charge_status_card_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("unit_charge_status_card_2").assertDoesNotExist()

        composeTestRule.onNodeWithTag("manager_charge_tracking_list")
            .performScrollToNode(hasTestTag("filter_charge_tracking_pending"))
        composeTestRule.onNodeWithTag("filter_charge_tracking_pending").performClick()
        composeTestRule.onNodeWithTag("manager_charge_tracking_list")
            .performScrollToNode(hasTestTag("unit_charge_status_card_2"))
        composeTestRule.onNodeWithTag("unit_charge_status_card_2").assertIsDisplayed()

        composeTestRule.onNodeWithTag("btn_unit_review_receipt_2").performScrollTo().performClick()
        assertEquals("p2", reviewedId)

        composeTestRule.onNodeWithTag("btn_unit_record_receipt_2").performScrollTo().performClick()
        assertEquals("u2", recordedUnitId)
    }

    @Test
    fun residentPaymentsScreenShowsMonthlyTrackerFiltersAndNewReceiptButton() {
        val unit = UnitEntity(
            id = "u1",
            buildingId = "b1",
            unitNumber = 3,
            floorNumber = 2,
            residentName = "مریم محمدی",
            residentPhone = "09123333333",
            areaSqm = 100.0,
            currentDebt = 300_000L,
            membershipStatus = "ACTIVE"
        )
        val approved = PaymentReceiptEntity(
            id = "p1",
            buildingId = "b1",
            unitId = "u1",
            unitNumber = 3,
            residentName = "مریم محمدی",
            amount = 500_000L,
            trackingNumber = "APP-111",
            dateTime = "1405/01/03",
            status = "Approved",
            paymentMethod = "SHABA_PAYA"
        )
        val pending = PaymentReceiptEntity(
            id = "p2",
            buildingId = "b1",
            unitId = "u1",
            unitNumber = 3,
            residentName = "مریم محمدی",
            amount = 300_000L,
            trackingNumber = "PEN-222",
            dateTime = "1405/01/08",
            status = "Pending",
            paymentMethod = "CARD_TO_CARD"
        )
        var clickedNewPayment = false

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = true) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    ResidentPaymentsScreen(
                        payments = listOf(approved, pending),
                        onNewPaymentClick = { clickedNewPayment = true },
                        formatCurrency = { "%,d تومان".format(it) },
                        currentUnit = unit,
                        monthlyChargeAmount = 500_000L
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("resident_monthly_charge_tracker_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("resident_payments_list")
            .performScrollToNode(hasText("کد پیگیری: APP-111"))
        composeTestRule.onNodeWithText("کد پیگیری: APP-111", useUnmergedTree = true).assertIsDisplayed()

        composeTestRule.onNodeWithTag("resident_payments_list")
            .performScrollToNode(hasTestTag("resident_filter_payments_pending"))
        composeTestRule.onNodeWithTag("resident_filter_payments_pending").performClick()
        composeTestRule.onNodeWithTag("resident_payments_list")
            .performScrollToNode(hasText("کد پیگیری: PEN-222"))
        composeTestRule.onNodeWithText("کد پیگیری: PEN-222", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("کد پیگیری: APP-111", useUnmergedTree = true).assertDoesNotExist()

        composeTestRule.onNodeWithTag("resident_payments_list")
            .performScrollToNode(hasTestTag("btn_resident_submit_bank_receipt"))
        composeTestRule.onNodeWithTag("btn_resident_submit_bank_receipt").performClick()
        assertTrue(clickedNewPayment)
    }

    @Test
    fun newPaymentDialogSupportsManagerUnitSelectionPaymentMethodAndAutoApprove() {
        val unit1 = UnitEntity(id = "u1", buildingId = "b1", unitNumber = 1, floorNumber = 1, residentName = "ساکن ۱", residentPhone = "09121111111", areaSqm = 85.0, currentDebt = 400_000L)
        val unit2 = UnitEntity(id = "u2", buildingId = "b1", unitNumber = 2, floorNumber = 1, residentName = "ساکن ۲", residentPhone = "09122222222", areaSqm = 90.0, currentDebt = 650_000L)

        var capturedAmount = 0L
        var capturedTracking = ""
        var capturedMethod = ""
        var capturedUnitId: String? = null
        var capturedAutoApprove = false

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    NewPaymentDialog(
                        currentDebt = 0L,
                        managerName = "مدیر",
                        managerPhone = "09120000000",
                        isManagerMode = true,
                        units = listOf(unit1, unit2),
                        preselectedUnitId = "u1",
                        onDismiss = {},
                        onSubmit = { amount, tracking, _, _, _, method, targetUnitId, autoApprove ->
                            capturedAmount = amount
                            capturedTracking = tracking
                            capturedMethod = method
                            capturedUnitId = targetUnitId
                            capturedAutoApprove = autoApprove
                        }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("manager_receipt_unit_chip_2").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("payment_method_chip_SHABA_PAYA").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("payment_amount_input").performScrollTo().performTextReplacement("650000")
        composeTestRule.onNodeWithTag("payment_tracking_input").performScrollTo().performTextInput("778899")
        composeTestRule.onNodeWithTag("submit_payment_button").performClick()

        assertEquals(650_000L, capturedAmount)
        assertEquals("778899", capturedTracking)
        assertEquals("SHABA_PAYA", capturedMethod)
        assertEquals("u2", capturedUnitId)
        assertTrue(capturedAutoApprove)
    }

    @Test
    fun newPaymentDialogResidentModeSubmitsPendingReceiptWithoutAutoApprove() {
        var capturedAmount = 0L
        var capturedTracking = ""
        var capturedUnitId: String? = "NON_NULL"
        var capturedAutoApprove = true

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    NewPaymentDialog(
                        currentDebt = 500_000L,
                        managerName = "مدیر",
                        managerPhone = "09120000000",
                        isManagerMode = false,
                        onDismiss = {},
                        onSubmit = { amount, tracking, _, _, _, _, targetUnitId, autoApprove ->
                            capturedAmount = amount
                            capturedTracking = tracking
                            capturedUnitId = targetUnitId
                            capturedAutoApprove = autoApprove
                        }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("manager_receipt_unit_chip_1").assertDoesNotExist()
        composeTestRule.onNodeWithTag("payment_tracking_input").performScrollTo().performTextInput("445566")
        composeTestRule.onNodeWithTag("submit_payment_button").performClick()

        assertEquals(500_000L, capturedAmount)
        assertEquals("445566", capturedTracking)
        assertEquals(null, capturedUnitId)
        assertFalse(capturedAutoApprove)
    }
}
