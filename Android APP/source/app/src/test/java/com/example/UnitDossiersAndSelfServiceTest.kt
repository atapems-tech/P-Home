package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import com.example.data.model.ExpenseEntity
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.UnitEntity
import com.example.data.repository.ReserveFundSettings
import com.example.data.repository.UnitDebtSplit
import com.example.ui.components.BulkAddUnitsDialog
import com.example.ui.components.BulkUnitSpec
import com.example.ui.components.EditUnitDialog
import com.example.ui.components.ResidentProfileUpdateRequestDialog
import com.example.ui.screens.ManagerUnitsScreen
import com.example.ui.screens.ResidentDashboardScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.util.CsvExcelExporter
import com.example.util.PersianDateUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class UnitDossiersAndSelfServiceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleUnit = UnitEntity(
        id = "u1",
        buildingId = "b1",
        unitNumber = 1,
        residentName = "سارا کریمی",
        residentPhone = "09351112233",
        areaSqm = 110.0,
        personCount = 3,
        membershipStatus = "Active",
        floorNumber = 1,
        currentDebt = 600_000L,
        secretAccessKey = "k1"
    )

    private val sampleUnit2 = UnitEntity(
        id = "u2",
        buildingId = "b1",
        unitNumber = 2,
        residentName = "علیرضا حسینی",
        residentPhone = "09121234567",
        areaSqm = 85.0,
        personCount = 2,
        membershipStatus = "Active",
        floorNumber = 2,
        currentDebt = 0L,
        secretAccessKey = "k2"
    )

    private val sampleSplits = mapOf(
        "u1" to UnitDebtSplit(
            unitId = "u1",
            ownerDebt = 200_000L,
            tenantDebt = 400_000L,
            ownerName = "مهدی رضایی",
            ownerPhone = "09129998877",
            ownerNationalId = "0012345678",
            ownershipSharePercent = 100.0,
            tenantName = "سارا کریمی",
            tenantPhone = "09351112233",
            occupancyType = UnitDebtSplit.OCCUPANCY_TENANT,
            parkingCount = 1,
            storageUnitNumber = "B-2"
        ),
        "u2" to UnitDebtSplit(
            unitId = "u2",
            ownerName = "علیرضا حسینی",
            occupancyType = UnitDebtSplit.OCCUPANCY_OWNER_RESIDENT,
            parkingCount = 2,
            storageUnitNumber = "A-5"
        )
    )

    @Test
    fun managerUnitsScreen_filtersByOccupancyDebtAndFloor() {
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MyApplicationTheme {
                    ManagerUnitsScreen(
                        units = listOf(sampleUnit, sampleUnit2),
                        pendingUnits = emptyList(),
                        debtSplits = sampleSplits,
                        onApproveMembership = { _, _, _ -> },
                        onRejectMembership = { _, _, _ -> },
                        onSelectUnitAsResident = {},
                        formatCurrency = { PersianDateUtil.formatCurrencyToman(it) },
                        formatMonthlyCharge = { "۱,۰۰۰,۰۰۰ تومان" },
                        onBulkAddUnitsClick = {},
                        onExportUnitsCsv = {}
                    )
                }
            }
        }

        // Owner pill and storage show on card 1
        composeRule.onNodeWithText("مالک: مهدی رضایی", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("انباری B-2", substring = true).assertIsDisplayed()

        // Filter by TENANT hides unit 2
        composeRule.onNodeWithTag("filter_units_TENANT").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("unit_item_1").assertIsDisplayed()
        composeRule.onNodeWithTag("unit_item_2").assertDoesNotExist()

        // Filter by floor 2 shows unit 2 when ALL selected
        composeRule.onNodeWithTag("filter_units_ALL").performScrollTo().performClick()
        composeRule.onNodeWithTag("filter_floor_2").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("unit_item_2").assertIsDisplayed()
        composeRule.onNodeWithTag("unit_item_1").assertDoesNotExist()
    }

    @Test
    fun bulkAddUnitsDialog_floorBasedNumberingSkipsExistingDuplicates() {
        var created: List<BulkUnitSpec> = emptyList()
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MyApplicationTheme {
                    BulkAddUnitsDialog(
                        existingUnitNumbers = setOf(101),
                        defaultFloors = 2,
                        defaultUnitsPerFloor = 2,
                        onDismiss = {},
                        onConfirm = { created = it }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("bulk_mode_floor_based").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_confirm_bulk_add_units").performClick()

        // Floors 1..2, 2 units/floor => 101, 102, 201, 202 minus existing 101 = 3 units
        assertEquals(3, created.size)
        assertEquals(listOf(102, 201, 202), created.map { it.unitNumber })
    }

    @Test
    fun editUnitDialog_savesUnifiedOwnerAndSplitMetadata() {
        var savedUnit: UnitEntity? = null
        var savedSplit: UnitDebtSplit? = null
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MyApplicationTheme {
                    EditUnitDialog(
                        unit = sampleUnit,
                        existingSplit = sampleSplits["u1"],
                        existingUnitNumbers = setOf(1, 2),
                        onDismiss = {},
                        onSave = {},
                        onSaveAdvanced = { u, s ->
                            savedUnit = u
                            savedSplit = s
                        },
                        onDelete = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("input_storage_number").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("input_storage_number").performScrollTo().performTextInput("C-9")
        composeRule.onNodeWithTag("edit_unit_save_button").performClick()

        assertEquals(1, savedUnit?.unitNumber)
        assertEquals("C-9", savedSplit?.storageUnitNumber)
        assertEquals("مهدی رضایی", savedSplit?.ownerName)
        assertEquals(UnitDebtSplit.OCCUPANCY_TENANT, savedSplit?.occupancyType)
    }

    @Test
    fun residentDashboard_exposesSelfServiceAndTransparency() {
        var statementOpened = false
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MyApplicationTheme {
                    ResidentDashboardScreen(
                        building = null,
                        currentUnit = sampleUnit,
                        allUnits = listOf(sampleUnit),
                        payments = emptyList(),
                        tickets = emptyList(),
                        announcements = emptyList(),
                        isManagerOnline = true,
                        lastSyncTimestamp = 0L,
                        onSelectUnit = {},
                        onNewPaymentClick = {},
                        onNewTicketClick = {},
                        onViewAllPayments = {},
                        onViewAllTickets = {},
                        formatCurrency = { PersianDateUtil.formatCurrencyToman(it) },
                        formatMonthlyCharge = { "۱,۰۰۰,۰۰۰ تومان" },
                        onOpenUnitStatement = { statementOpened = true },
                        reserveFund = ReserveFundSettings(allocationPercent = 20.0, targetAmount = 10_000_000L),
                        totalBuildingBalance = 5_000_000L,
                        onOpenProfileUpdateRequest = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("resident_dashboard_tab_payments").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("resident_home_container")
            .performScrollToNode(hasTestTag("btn_resident_open_statement_pdf"))
        composeRule.onNodeWithTag("btn_resident_open_statement_pdf").performClick()
        assertTrue(statementOpened)

        composeRule.onNodeWithTag("resident_dashboard_tab_services").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("resident_home_container")
            .performScrollToNode(hasTestTag("btn_resident_profile_update_request"))
        composeRule.onNodeWithTag("btn_resident_profile_update_request").assertIsDisplayed()
    }

    @Test
    fun residentProfileUpdateRequestDialog_formatsStructuredMessageForManager() {
        var requestBody = ""
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MyApplicationTheme {
                    ResidentProfileUpdateRequestDialog(
                        unit = sampleUnit,
                        onDismiss = {},
                        onSubmitRequest = { requestBody = it }
                    )
                }
            }
        }
        composeRule.onNodeWithTag("profile_req_notes").performScrollTo().performTextInput("شماره پارکینگ من ۲ است")
        composeRule.onNodeWithTag("btn_submit_profile_request").performClick()
        assertTrue(requestBody.contains("شماره پارکینگ من ۲ است"))
        assertTrue(requestBody.contains("واحد ۱"))
    }

    @Test
    fun csvExcelExporter_includesUtf8BomAndPersianHeadersAndPreventsFormulaInjection() {
        val unitsCsv = CsvExcelExporter.buildUnitsCsv(listOf(sampleUnit), sampleSplits)
        assertTrue(unitsCsv.startsWith("\uFEFF"))
        assertTrue(unitsCsv.contains("شماره واحد"))
        assertTrue(unitsCsv.contains("نام مالک"))
        assertTrue(unitsCsv.contains("مهدی رضایی"))
        assertTrue(unitsCsv.contains("B-2"))

        val expensesCsv = CsvExcelExporter.buildExpensesCsv(
            listOf(
                ExpenseEntity(
                    id = "e1",
                    buildingId = "b1",
                    title = "=SUM(A1)",
                    category = "FACILITIES",
                    amount = 350_000L,
                    date = "1404/01/01",
                    description = "تعمیر پمپ",
                    vendorName = "تاسیسات آریا"
                )
            )
        )
        assertTrue(expensesCsv.startsWith("\uFEFF"))
        assertTrue(expensesCsv.contains("'=SUM(A1)"))

        val paymentsCsv = CsvExcelExporter.buildPaymentsCsv(
            payments = listOf(
                PaymentReceiptEntity(
                    id = "p1",
                    buildingId = "b1",
                    unitId = "u1",
                    unitNumber = 1,
                    residentName = "سارا کریمی",
                    amount = 500_000L,
                    trackingNumber = "TRK-99",
                    dateTime = "1404/01/02",
                    status = "APPROVED",
                    note = "شارژ فروردین"
                )
            ),
            units = listOf(sampleUnit)
        )
        assertTrue(paymentsCsv.contains("تأیید شده"))
        assertTrue(paymentsCsv.contains("TRK-99"))
    }
}
