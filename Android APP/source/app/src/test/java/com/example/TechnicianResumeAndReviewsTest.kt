package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderStatus
import com.example.data.model.RepairServiceCategory
import com.example.data.model.ScheduledServiceEntity
import com.example.data.model.TechnicianEntity
import com.example.data.repository.MaintenanceEnhancementsStore
import com.example.data.repository.TechnicianResumeProfile
import com.example.data.repository.TechnicianReview
import com.example.ui.components.EditTechnicianResumeDialog
import com.example.ui.components.TechnicianProfileResumeDialog
import com.example.ui.components.TechniciansDirectorySection
import com.example.ui.components.matchesTechnicianOrder
import com.example.ui.components.matchesTechnicianService
import com.example.ui.screens.ManagerTicketsScreen
import com.example.ui.screens.ResidentTicketsScreen
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class TechnicianResumeAndReviewsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var store: MaintenanceEnhancementsStore
    private val bldId = "bld_tech_resume_test"

    private val elevTech = TechnicianEntity(
        id = "tech_1",
        buildingId = bldId,
        fullName = "مهندس رضا کریمی",
        phoneNumber = "09121112233",
        companyName = "آسانسور البرز",
        specialtiesCsv = RepairServiceCategory.ELEVATOR,
        isOnline = true,
        isVerified = true,
        ratingAverage = 4.5,
        completedJobsCount = 12
    )

    private val hvacTech = TechnicianEntity(
        id = "tech_2",
        buildingId = bldId,
        fullName = "استاد حسین رضایی",
        phoneNumber = "09123334455",
        companyName = "تاسیسات پارس",
        specialtiesCsv = RepairServiceCategory.HVAC,
        isOnline = false,
        isVerified = true,
        ratingAverage = 4.8,
        completedJobsCount = 24
    )

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("parmis_maintenance_enhancements", Context.MODE_PRIVATE)
            .edit().clear().commit()
        store = MaintenanceEnhancementsStore(context)
        store.loadForBuilding(bldId)
    }

    @Test
    fun store_persistsTechnicianResumeAndDeletesReviews() {
        val profile = TechnicianResumeProfile(
            technicianId = elevTech.id,
            buildingId = bldId,
            yearsOfExperience = 11,
            bio = "متخصص سرویس و بازسازی آسانسورهای کششی و هیدرولیک",
            certifications = listOf("گواهی فنی و حرفه‌ای", "مجوز سندیکای آسانسور"),
            serviceHours = "۲۴ ساعته",
            baseFeeNote = "بازدید اول رایگان",
            warrantyPolicy = "۶ ماه ضمانت اجرت"
        )
        store.saveResume(bldId, profile)

        val addedReview = store.addReview(
            bldId,
            TechnicianReview(
                buildingId = bldId,
                technicianId = elevTech.id,
                technicianName = elevTech.fullName,
                unitNumber = 4,
                reviewerName = "سارا احمدی",
                reviewerRole = "RESIDENT",
                rating = 5,
                comment = "بسیار خوش‌قول و حرفه‌ای"
            )
        )

        val reloaded = MaintenanceEnhancementsStore(context).also { it.loadForBuilding(bldId) }
        val loadedProfile = reloaded.getResume(elevTech.id)
        assertNotNull(loadedProfile)
        assertEquals(11, loadedProfile?.yearsOfExperience)
        assertEquals(2, loadedProfile?.certifications?.size)
        assertEquals(1, reloaded.reviews.value.size)

        reloaded.deleteReview(bldId, addedReview.id)
        val afterDelete = MaintenanceEnhancementsStore(context).also { it.loadForBuilding(bldId) }
        assertTrue(afterDelete.reviews.value.isEmpty())
    }

    @Test
    fun matchers_matchOrdersAndServicesByNormalizedPhoneNameAndCompany() {
        val orderByPersianPhone = RepairOrderEntity(
            id = "o1",
            buildingId = bldId,
            unitId = "u1",
            unitNumber = 1,
            requestedByName = "علی رضایی",
            orderCode = "RO-101",
            title = "تنظیم درب کابین",
            technicianPhone = "۰۹۱۲۱۱۱۲۲۳۳",
            technicianName = "نام متفاوت"
        )
        val orderByName = RepairOrderEntity(
            id = "o2",
            buildingId = bldId,
            unitId = "u2",
            unitNumber = 2,
            requestedByName = "مریم کریمی",
            orderCode = "RO-102",
            title = "تعویض سیم بکسل",
            technicianName = "مهندس رضا کریمی"
        )
        val unrelatedOrder = RepairOrderEntity(
            id = "o3",
            buildingId = bldId,
            unitId = "u3",
            unitNumber = 3,
            requestedByName = "حسین نوری",
            orderCode = "RO-103",
            title = "تعمیر پمپ آب",
            technicianName = "شخص دیگر",
            technicianPhone = "09350000000"
        )

        assertTrue(matchesTechnicianOrder(elevTech, orderByPersianPhone))
        assertTrue(matchesTechnicianOrder(elevTech, orderByName))
        assertFalse(matchesTechnicianOrder(elevTech, unrelatedOrder))

        val serviceByCompany = ScheduledServiceEntity(
            id = "s1",
            buildingId = bldId,
            title = "سرویس ماهانه آسانسور",
            serviceCategory = RepairServiceCategory.ELEVATOR,
            vendorName = "شرکت آسانسور البرز"
        )
        assertTrue(matchesTechnicianService(elevTech, serviceByCompany))
        assertFalse(matchesTechnicianService(hvacTech, serviceByCompany))
    }

    @Test
    fun directorySection_filtersByCategoryAndTriggersResumeAndRateCallbacks() {
        var openedTech: TechnicianEntity? = null
        var ratedTech: TechnicianEntity? = null

        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    TechniciansDirectorySection(
                        technicians = listOf(elevTech, hvacTech),
                        isManagerMode = true,
                        onOpenTechnicianProfile = { openedTech = it },
                        onRateTechnicianClick = { ratedTech = it }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("tech_dir_card_tech_1").assertIsDisplayed()
        composeRule.onNodeWithTag("tech_dir_card_tech_2").assertIsDisplayed()

        composeRule.onNodeWithTag("tech_dir_filter_ELEVATOR").performClick()
        composeRule.onNodeWithTag("tech_dir_card_tech_1").assertIsDisplayed()
        composeRule.onNodeWithTag("tech_dir_card_tech_2").assertDoesNotExist()

        composeRule.onNodeWithTag("tech_dir_open_resume_tech_1").performClick()
        assertEquals("tech_1", openedTech?.id)

        composeRule.onNodeWithTag("tech_dir_rate_tech_1").performClick()
        assertEquals("tech_1", ratedTech?.id)
    }

    @Test
    fun profileResumeDialog_switchesAcrossTabsAndShowsReviewsAndWorkHistory() {
        var rateClicked = false
        val resume = TechnicianResumeProfile(
            technicianId = elevTech.id,
            buildingId = bldId,
            yearsOfExperience = 9,
            bio = "تخصص ویژه در نگهداری آسانسورهای ساختمانی",
            certifications = listOf("گواهی فنی آسانسور")
        )
        val review = TechnicianReview(
            id = "rev_1",
            buildingId = bldId,
            technicianId = elevTech.id,
            technicianName = elevTech.fullName,
            unitNumber = 3,
            reviewerName = "علی نوری",
            reviewerRole = "RESIDENT",
            rating = 5,
            comment = "سرویس سریع و دقیق انجام شد"
        )
        val order = RepairOrderEntity(
            id = "ord_1",
            buildingId = bldId,
            unitId = "u3",
            unitNumber = 3,
            requestedByName = "علی نوری",
            orderCode = "RO-205",
            title = "تعمیر موتور آسانسور",
            serviceCategory = RepairServiceCategory.ELEVATOR,
            status = RepairOrderStatus.COMPLETED,
            technicianName = elevTech.fullName,
            technicianPhone = elevTech.phoneNumber,
            finalCost = 2_500_000L
        )

        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    TechnicianProfileResumeDialog(
                        technician = elevTech,
                        resume = resume,
                        reviews = listOf(review),
                        repairOrders = listOf(order),
                        scheduledServices = emptyList(),
                        isManagerMode = true,
                        formatCurrency = { "%,d تومان".format(it) },
                        onRateTechnicianClick = { rateClicked = true },
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("technician_profile_resume_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("تخصص ویژه در نگهداری آسانسورهای ساختمانی").assertIsDisplayed()

        composeRule.onNodeWithTag("tech_profile_tab_reviews").performClick()
        composeRule.onNodeWithTag("tech_review_item_rev_1").assertIsDisplayed()
        composeRule.onNodeWithText("سرویس سریع و دقیق انجام شد").assertIsDisplayed()

        composeRule.onNodeWithTag("tech_profile_tab_history").performClick()
        composeRule.onNodeWithTag("tech_history_order_RO-205").assertIsDisplayed()

        composeRule.onNodeWithTag("tech_profile_rate_button").performClick()
        assertTrue(rateClicked)
    }

    @Test
    fun editResumeDialog_addsCertificationAndSavesProfile() {
        var saved: TechnicianResumeProfile? = null

        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    EditTechnicianResumeDialog(
                        technician = elevTech,
                        initialResume = null,
                        onSave = { saved = it },
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("edit_technician_resume_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("resume_years_input").performTextInput("8")
        composeRule.onNodeWithTag("resume_bio_input").performTextInput("سابقه همکاری با مجتمع‌های مسکونی")
        composeRule.onNodeWithTag("resume_cert_input").performTextInput("گواهی ایمنی کار در ارتفاع")
        composeRule.onNodeWithTag("resume_add_cert_button").performClick()
        composeRule.onNodeWithTag("save_technician_resume_button").performClick()

        assertNotNull(saved)
        assertEquals(8, saved?.yearsOfExperience)
        assertTrue(saved?.certifications?.contains("گواهی ایمنی کار در ارتفاع") == true)
    }

    @Test
    fun ticketsScreens_exposeTechniciansSegmentForManagerAndResident() {
        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    ManagerTicketsScreen(
                        tickets = emptyList(),
                        technicians = listOf(elevTech),
                        onReviewTicket = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("manager_segment_technicians").performClick()
        composeRule.onNodeWithTag("tech_dir_card_tech_1").assertIsDisplayed()
    }

    @Test
    fun residentTicketsScreen_exposesTechniciansSegment() {
        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    ResidentTicketsScreen(
                        tickets = emptyList(),
                        technicians = listOf(elevTech),
                        onNewTicketClick = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("resident_segment_technicians").performClick()
        composeRule.onNodeWithTag("tech_dir_card_tech_1").assertIsDisplayed()
    }
}
