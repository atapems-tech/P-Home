package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.AccountingEnhancementsStore
import com.example.data.repository.UnitDebtSplit
import com.example.ui.components.AddUnitDialog
import com.example.ui.components.AddUnitFormData
import com.example.ui.components.UnitOccupancyType
import com.example.ui.theme.MyApplicationTheme
import com.example.util.PersianDateUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class AdvancedAddUnitDialogTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun duplicateUnitNumber_showsErrorAndBlocksSubmit() {
        var submitted: AddUnitFormData? = null
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MyApplicationTheme {
                    AddUnitDialog(
                        suggestedUnitNumber = 2,
                        existingUnitNumbers = setOf(1, 2, 3),
                        onDismiss = {},
                        onConfirmAdvanced = { submitted = it }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("btn_submit_add_unit").performClick()
        composeRule.onNodeWithTag("add_unit_error_banner").assertIsDisplayed()
        assertNull(submitted)
    }

    @Test
    fun areaPreset_updatesLiveMonthlyChargePreview() {
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MyApplicationTheme {
                    AddUnitDialog(
                        suggestedUnitNumber = 4,
                        calculatePreviewCharge = { area, persons -> (area * 10_000).toLong() + persons * 50_000L },
                        onDismiss = {}
                    )
                }
            }
        }

        // Default area = 85, persons = 3 => 850,000 + 150,000 = 1,000,000
        composeRule.onNodeWithTag("preview_monthly_charge")
            .performScrollTo()
            .assertTextContains(PersianDateUtil.formatCurrencyToman(1_000_000L))

        composeRule.onNodeWithTag("area_preset_140").performScrollTo().performClick()
        // Area = 140, persons = 3 => 1,400,000 + 150,000 = 1,550,000
        composeRule.onNodeWithTag("preview_monthly_charge")
            .performScrollTo()
            .assertTextContains(PersianDateUtil.formatCurrencyToman(1_550_000L))
    }

    @Test
    fun tenantMode_debtSplit_andSaveAndAddAnother_submitsRichProfileAndIncrementsUnit() {
        val submissions = mutableListOf<AddUnitFormData>()
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MyApplicationTheme {
                    AddUnitDialog(
                        suggestedUnitNumber = 5,
                        existingUnitNumbers = setOf(1, 2, 3, 4),
                        onDismiss = {},
                        onConfirmAdvanced = { submissions.add(it) }
                    )
                }
            }
        }

        // Tab 0: specs
        composeRule.onNodeWithTag("area_preset_110").performScrollTo().performClick()
        composeRule.onNodeWithTag("btn_inc_parking").performScrollTo().performClick()
        composeRule.onNodeWithTag("input_storage_number").performScrollTo().performTextInput("B-4")
        composeRule.onNodeWithTag("occupancy_tenant").performScrollTo().performClick()

        // Tab 1: owner + tenant
        composeRule.onNodeWithTag("tab_owner_info").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tenant_details_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("input_owner_name").performScrollTo().performTextInput("علیرضا حسینی")
        composeRule.onNodeWithTag("input_owner_phone").performScrollTo().performTextInput("09121234567")
        composeRule.onNodeWithTag("input_owner_national_id").performScrollTo().performTextInput("0012345678")
        composeRule.onNodeWithTag("input_ownership_share").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("input_ownership_share").performScrollTo().performTextInput("50")
        composeRule.onNodeWithTag("input_resident_name").performScrollTo().performTextInput("سارا کریمی")
        composeRule.onNodeWithTag("input_resident_phone").performScrollTo().performTextInput("09351112233")

        // Tab 2: split debt + save and add another
        composeRule.onNodeWithTag("tab_unit_finance").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("debt_mode_split").performScrollTo().performClick()
        composeRule.onNodeWithTag("input_owner_initial_debt").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("input_owner_initial_debt").performScrollTo().performTextInput("300000")
        composeRule.onNodeWithTag("input_tenant_initial_debt").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("input_tenant_initial_debt").performScrollTo().performTextInput("450000")
        composeRule.onNodeWithTag("computed_total_debt")
            .performScrollTo()
            .assertTextContains(PersianDateUtil.formatCurrencyToman(750_000L))

        composeRule.onNodeWithTag("btn_submit_and_add_another").performClick()
        composeRule.waitForIdle()

        assertEquals(1, submissions.size)
        val first = submissions.first()
        assertEquals(5, first.unitNumber)
        assertEquals(110.0, first.areaSqm, 0.01)
        assertEquals(2, first.parkingCount)
        assertEquals("B-4", first.storageUnitNumber)
        assertEquals(UnitOccupancyType.TENANT, first.occupancyType)
        assertEquals("علیرضا حسینی", first.ownerName)
        assertEquals("09121234567", first.ownerPhone)
        assertEquals("0012345678", first.ownerNationalId)
        assertEquals(50.0, first.ownershipSharePercent, 0.01)
        assertEquals("سارا کریمی", first.tenantName)
        assertEquals("سارا کریمی", first.primaryResidentName)
        assertEquals("09351112233", first.primaryResidentPhone)
        assertEquals(750_000L, first.initialDebt)
        assertTrue(first.saveAndAddAnother)

        // Dialog stayed open, reset to Tab 0 with success banner and incremented unit number (6)
        composeRule.onNodeWithTag("add_unit_success_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("input_unit_number").assertTextContains("6")
    }

    @Test
    fun unitDebtSplit_persistsAndRoundTripsAllOwnerProfileFields() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = AccountingEnhancementsStore(context)
        val bldId = "test_bld_adv_unit"
        val split = UnitDebtSplit(
            unitId = "unit_99",
            ownerDebt = 250_000L,
            tenantDebt = 500_000L,
            ownerName = "مهدی رضایی",
            tenantName = "نیلوفر احمدی",
            ownerPhone = "09123334455",
            ownerNationalId = "0087654321",
            ownershipSharePercent = 75.5,
            tenantPhone = "09369998877",
            occupancyType = UnitDebtSplit.OCCUPANCY_TENANT,
            parkingCount = 2,
            storageUnitNumber = "A-7",
            notes = "پارکینگ مستقل در طبقه منفی یک",
            updatedAt = 123_456L
        )

        store.saveDebtSplit(bldId, split)
        val reloaded = AccountingEnhancementsStore(context).getDebtSplit(bldId, "unit_99")
        assertNotNull(reloaded)
        reloaded!!
        assertEquals("مهدی رضایی", reloaded.ownerName)
        assertEquals("09123334455", reloaded.ownerPhone)
        assertEquals("0087654321", reloaded.ownerNationalId)
        assertEquals(75.5, reloaded.ownershipSharePercent, 0.01)
        assertEquals("نیلوفر احمدی", reloaded.tenantName)
        assertEquals("09369998877", reloaded.tenantPhone)
        assertEquals(UnitDebtSplit.OCCUPANCY_TENANT, reloaded.occupancyType)
        assertEquals(2, reloaded.parkingCount)
        assertEquals("A-7", reloaded.storageUnitNumber)
        assertEquals("پارکینگ مستقل در طبقه منفی یک", reloaded.notes)
        assertEquals(750_000L, reloaded.totalSplitDebt)
        assertTrue(reloaded.hasOwnerProfile())
    }
}
