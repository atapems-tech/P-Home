package com.example

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderScope
import com.example.data.model.RepairOrderStatus
import com.example.data.model.RepairServiceCategory
import com.example.data.model.RepairUrgency
import com.example.data.model.TechnicianEntity
import com.example.data.model.UnitEntity
import com.example.ui.components.CreateRepairOrderDialog
import com.example.ui.components.RepairOrdersBoard
import com.example.ui.components.SuperappServiceCatalogDialog
import com.example.ui.viewmodel.UserRole
import com.example.util.PersianDateUtil
import com.example.util.ServiceSuperappCatalog
import com.example.util.SuperappCategoryGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class SuperappCatalogAndWizardTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleTech(
        id: String,
        name: String,
        specialties: String,
        verified: Boolean,
        online: Boolean,
        rating: Double,
        jobs: Int
    ) = TechnicianEntity(
        id = id,
        buildingId = "b-1",
        fullName = name,
        phoneNumber = "09120000001",
        specialtiesCsv = specialties,
        isVerified = verified,
        isOnline = online,
        ratingAverage = rating,
        completedJobsCount = jobs
    )

    @Test
    fun catalog_hasAll14CategoriesAndFiltersCorrectly() {
        assertEquals(14, RepairServiceCategory.OPTIONS.size)
        assertEquals(14, ServiceSuperappCatalog.categories.size)
        assertTrue(ServiceSuperappCatalog.allSubServices.size >= 45)

        val sofaResults = ServiceSuperappCatalog.searchCatalog(query = "مبل‌شویی")
        assertEquals(1, sofaResults.size)
        assertEquals(RepairServiceCategory.CLEANING, sofaResults.first().key)
        assertTrue(sofaResults.first().subServices.any { it.id == "cln_sofa" })

        val autoGroup = ServiceSuperappCatalog.searchCatalog(
            query = "",
            group = SuperappCategoryGroup.AUTO_LIFESTYLE
        )
        assertEquals(4, autoGroup.size)

        val commonPopular = ServiceSuperappCatalog.searchCatalog(
            query = "",
            popularOnly = true,
            scopeFilter = RepairOrderScope.COMMON_AREA
        )
        assertTrue(commonPopular.isNotEmpty())
        assertTrue(
            commonPopular.all { cat ->
                cat.subServices.all { it.isPopular && it.recommendedScope == RepairOrderScope.COMMON_AREA }
            }
        )
    }

    @Test
    fun estimateBundle_appliesHandymanDiscountsAndUrgencyMultipliers() {
        val faucet = ServiceSuperappCatalog.subServiceById("plb_faucet")!!
        val socket = ServiceSuperappCatalog.subServiceById("elc_socket")!!
        val lock = ServiceSuperappCatalog.subServiceById("gen_lock")!!

        val singleNormal = ServiceSuperappCatalog.estimateBundle(listOf(faucet), RepairServiceCategory.PLUMBING, RepairUrgency.NORMAL)
        assertEquals(0, singleNormal.discountPercent)
        assertFalse(singleNormal.isHandymanBundle)

        val doubleNormal = ServiceSuperappCatalog.estimateBundle(listOf(faucet, socket), RepairServiceCategory.GENERAL, RepairUrgency.NORMAL)
        assertEquals(10, doubleNormal.discountPercent)
        assertTrue(doubleNormal.isHandymanBundle)

        val tripleNormal = ServiceSuperappCatalog.estimateBundle(listOf(faucet, socket, lock), RepairServiceCategory.GENERAL, RepairUrgency.NORMAL)
        assertEquals(15, tripleNormal.discountPercent)
        assertTrue(tripleNormal.isHandymanBundle)
        assertTrue(tripleNormal.discountedMin < tripleNormal.rawMin)

        val singleHigh = ServiceSuperappCatalog.estimateBundle(listOf(faucet), RepairServiceCategory.PLUMBING, RepairUrgency.HIGH)
        val singleEmergency = ServiceSuperappCatalog.estimateBundle(listOf(faucet), RepairServiceCategory.PLUMBING, RepairUrgency.EMERGENCY)
        assertTrue(singleHigh.discountedMin > singleNormal.discountedMin)
        assertTrue(singleEmergency.discountedMin > singleHigh.discountedMin)
    }

    @Test
    fun matchTopTechnicians_ranksVerifiedOnlineExactFirst_maxThree() {
        val techs = listOf(
            sampleTech("t1", "متخصص تاییدنشده آفلاین", ",PLUMBING,", verified = false, online = false, rating = 4.9, jobs = 20),
            sampleTech("t2", "متخصص تاییدشده آنلاین", ",PLUMBING,ELECTRICAL,", verified = true, online = true, rating = 4.8, jobs = 15),
            sampleTech("t3", "متخصص آنلاین", ",PLUMBING,", verified = false, online = true, rating = 4.5, jobs = 8),
            sampleTech("t4", "آچار فرانسه تاییدشده", ",GENERAL,", verified = true, online = true, rating = 4.6, jobs = 10),
            sampleTech("t5", "متخصص تاییدشده آفلاین", ",PLUMBING,", verified = true, online = false, rating = 4.7, jobs = 12),
            sampleTech("t6", "دامپزشک", ",PET_CARE,", verified = true, online = true, rating = 5.0, jobs = 30)
        )

        val matched = ServiceSuperappCatalog.matchTopTechnicians(
            technicians = techs,
            categoryKeys = setOf(RepairServiceCategory.PLUMBING, RepairServiceCategory.ELECTRICAL),
            maxResults = 3
        )
        assertEquals(3, matched.size)
        assertEquals("t2", matched.first().technician.id)
        assertTrue(matched.first().matchReasons.isNotEmpty())
        assertFalse(matched.any { it.technician.id == "t6" })
    }

    @Test
    fun orderMetadata_roundTripsThroughDescription() {
        val faucet = ServiceSuperappCatalog.subServiceById("plb_faucet")!!
        val socket = ServiceSuperappCatalog.subServiceById("elc_socket")!!
        val estimate = ServiceSuperappCatalog.estimateBundle(listOf(faucet, socket), RepairServiceCategory.GENERAL, RepairUrgency.NORMAL)

        val composed = ServiceSuperappCatalog.composeOrderDescription(
            userDescription = "نصب شیر و پریز آشپزخانه",
            estimate = estimate,
            formatCurrency = { "${PersianDateUtil.formatInt(it.toInt())} تومان" }
        )
        val order = RepairOrderEntity(
            id = "ord-1",
            orderCode = "RO-100",
            buildingId = "b-1",
            unitId = "u-1",
            unitNumber = 2,
            scope = RepairOrderScope.PRIVATE_UNIT,
            serviceCategory = RepairServiceCategory.GENERAL,
            requestedByName = "ساکن آزمایشی",
            title = "پکیج آچار فرانسه (۲ خدمت)",
            description = composed
        )

        val parsed = ServiceSuperappCatalog.parseOrderMetadata(order)
        assertTrue(parsed.isHandymanBundle)
        assertEquals(2, parsed.bundleItemsCount)
        assertTrue(parsed.isInsured)
        assertEquals(30, parsed.warrantyDays)
    }

    @Test
    fun superappServiceCatalogDialog_searchesAndBooksSubService() {
        var bookedCategory: String? = null
        var bookedSubs: List<String> = emptyList()
        var bookedHandyman = false

        composeRule.setContent {
            MaterialTheme {
                SuperappServiceCatalogDialog(
                    formatCurrency = { "$it تومان" },
                    onDismiss = {},
                    onSelectCategoryForWizard = { cat, subs, handyman ->
                        bookedCategory = cat
                        bookedSubs = subs
                        bookedHandyman = handyman
                    }
                )
            }
        }

        composeRule.onNodeWithTag("handyman_bundle_promo_card").assertIsDisplayed()
        composeRule.onNodeWithTag("superapp_catalog_search_input").performTextInput("مبل‌شویی")
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("catalog_book_sub_cln_sofa"))
        composeRule.onNodeWithTag("catalog_book_sub_cln_sofa").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(RepairServiceCategory.CLEANING, bookedCategory)
        assertEquals(listOf("cln_sofa"), bookedSubs)
        assertFalse(bookedHandyman)
    }

    @Test
    fun createRepairOrderWizard_walksAllThreeStepsAndSubmits() {
        val tech = sampleTech("t-verified", "مهندس رضا کریمی", ",GENERAL,PLUMBING,", verified = true, online = true, rating = 4.9, jobs = 12)
        val unit = UnitEntity(
            id = "u-1",
            buildingId = "b-1",
            unitNumber = 1,
            residentName = "ساکن آزمایشی",
            residentPhone = "09120000002",
            areaSqm = 100.0
        )

        var submittedEstimate = 0L
        var submittedTitle = ""
        var submittedDescription = ""
        var recurringCreated = false

        composeRule.setContent {
            MaterialTheme {
                CreateRepairOrderDialog(
                    units = listOf(unit),
                    currentRole = UserRole.MANAGER,
                    currentResidentUnit = unit,
                    availableTechnicians = listOf(tech),
                    initialHandymanMode = false,
                    formatCurrency = { "$it تومان" },
                    onCreateRecurringSchedule = { _, _, _, _, _ -> recurringCreated = true },
                    onDismiss = {},
                    onSubmitWithEstimate = { _, _, _, title, desc, _, _, est ->
                        submittedTitle = title
                        submittedDescription = desc
                        submittedEstimate = est
                    },
                    onSubmit = { _, _, _, _, _, _, _ -> }
                )
            }
        }

        // Step 0: toggle Handyman mode & go next
        composeRule.onNodeWithTag("wizard_handyman_mode_toggle").performClick()
        composeRule.onNodeWithTag("wizard_next_button").performClick()
        composeRule.waitForIdle()

        // Step 1: check transparent estimate, insurance badge, and toggle recurring switch
        composeRule.onNodeWithTag("transparent_price_estimate_card").assertIsDisplayed()
        composeRule.onNodeWithTag("insurance_warranty_badge_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("wizard_recurring_switch").performScrollTo().performClick()
        composeRule.onNodeWithTag("wizard_next_button").performClick()
        composeRule.waitForIdle()

        // Step 2: matched technician preview card & submit
        composeRule.onNodeWithTag("matched_tech_card_t-verified").assertIsDisplayed()
        composeRule.onNodeWithTag("submit_repair_order_button").performClick()

        assertTrue(submittedEstimate > 0L)
        assertTrue(submittedTitle.isNotBlank())
        assertTrue(submittedDescription.contains("بیمه و ضمانت"))
        assertTrue(recurringCreated)
    }

    @Test
    fun repairOrdersBoard_showsSuperappBadgesAndRepeatOrderAction() {
        var repeatedOrderId: String? = null
        val completedOrder = RepairOrderEntity(
            id = "ord-done",
            orderCode = "RO-500",
            buildingId = "b-1",
            unitId = "u-1",
            unitNumber = 3,
            scope = RepairOrderScope.PRIVATE_UNIT,
            serviceCategory = RepairServiceCategory.GENERAL,
            status = RepairOrderStatus.COMPLETED,
            requestedByName = "ساکن آزمایشی",
            title = "پکیج آچار فرانسه (۲ خدمت)",
            description = "• بسته آچار فرانسه (۲ خدمت با ۱۰٪ تخفیف بسته‌ای)\n• پوشش: بیمه و ضمانت کیفیت (ضمانت ۳۰ روزه P-Home)"
        )

        composeRule.setContent {
            MaterialTheme {
                RepairOrdersBoard(
                    orders = listOf(completedOrder),
                    isManagerMode = false,
                    formatCurrency = { "$it تومان" },
                    onCreateOrderClick = {},
                    onOrderActionClick = {},
                    onOpenSuperappCatalog = {},
                    onRepeatOrderClick = { repeatedOrderId = it.id }
                )
            }
        }

        composeRule.onNodeWithTag("repair_board_open_superapp_catalog").assertIsDisplayed()
        composeRule.onNodeWithTag("repair_order_card_RO-500").assertIsDisplayed()
        composeRule.onNodeWithTag("order_handyman_badge_RO-500", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("order_insured_badge_RO-500", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("repeat_order_button_RO-500").assertIsDisplayed().performClick()

        assertEquals("ord-done", repeatedOrderId)
    }
}
