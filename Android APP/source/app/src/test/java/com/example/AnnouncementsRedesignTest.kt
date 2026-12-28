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
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import com.example.data.model.AnnouncementEntity
import com.example.data.model.UnitEntity
import com.example.data.repository.AnnouncementAudience
import com.example.data.repository.AnnouncementExtras
import com.example.data.repository.UnitDebtSplit
import com.example.data.repository.buildAnnouncementShareText
import com.example.ui.components.AnnouncementDraftResult
import com.example.ui.components.AnnouncementEditorDialog
import com.example.ui.screens.ManagerAnnouncementsScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.util.PersianDateUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class AnnouncementsRedesignTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val unitOwnerSettled = UnitEntity(
        id = "u1", buildingId = "b1", unitNumber = 1, floorNumber = 1,
        residentName = "علی احمدی", residentPhone = "09121111111", areaSqm = 100.0, currentDebt = 0L
    )
    private val unitTenantDebtor = UnitEntity(
        id = "u2", buildingId = "b1", unitNumber = 2, floorNumber = 2,
        residentName = "سارا کریمی", residentPhone = "09122222222", areaSqm = 120.0, currentDebt = 500_000L
    )
    private val sampleUnits = listOf(unitOwnerSettled, unitTenantDebtor)
    private val sampleSplits = mapOf(
        "u1" to UnitDebtSplit(unitId = "u1", occupancyType = "OWNER", ownerName = "علی احمدی"),
        "u2" to UnitDebtSplit(unitId = "u2", occupancyType = "TENANT", tenantName = "سارا کریمی")
    )

    private val activeAnnouncement = AnnouncementEntity(
        id = "a1",
        buildingId = "b1",
        title = "قطعی آب جهت تعمیر پمپ",
        content = "فردا ساعت ۹ صبح آب قطع است.",
        priority = "CRITICAL",
        publishDate = "۱۴۰۵/۰۹/۲۸",
        displayRange = "قطعی و تعمیرات • صبح (۸ تا ۱۲)"
    )

    private val expiredAnnouncement = AnnouncementEntity(
        id = "a2",
        buildingId = "b1",
        title = "اطلاعیه قدیمی منقضی‌شده",
        content = "این خبر منقضی شده است.",
        priority = "NORMAL",
        publishDate = "۱۴۰۴/۰۱/۱۰"
    )

    private val debtorsOnlyAnnouncement = AnnouncementEntity(
        id = "a3",
        buildingId = "b1",
        title = "یادآوری بدهی شارژ",
        content = "لطفاً بدهی معوق را تسویه کنید.",
        priority = "IMPORTANT",
        publishDate = "۱۴۰۵/۰۹/۲۹"
    )

    @Test
    fun announcementExtras_audienceMatchingExpiryAndShareTextWork() {
        val debtorsMeta = AnnouncementExtras(
            announcementId = "a3",
            audienceType = AnnouncementAudience.DEBTORS.code
        )
        assertFalse(debtorsMeta.matchesUnit(unitOwnerSettled, sampleSplits))
        assertTrue(debtorsMeta.matchesUnit(unitTenantDebtor, sampleSplits))

        val floorMeta = AnnouncementExtras(
            announcementId = "a1",
            audienceType = AnnouncementAudience.FLOORS.code,
            targetFloors = listOf(2)
        )
        assertFalse(floorMeta.matchesUnit(unitOwnerSettled, sampleSplits))
        assertTrue(floorMeta.matchesUnit(unitTenantDebtor, sampleSplits))

        val expiredMeta = AnnouncementExtras(
            announcementId = "a2",
            expiresAtJalali = "۱۴۰۰/۰۱/۰۱"
        )
        assertTrue(expiredMeta.isExpired(PersianDateUtil.JalaliDate(1405, 9, 29)))
        assertFalse(
            AnnouncementExtras(announcementId = "a1", expiresAtJalali = "۱۴۱۰/۰۱/۰۱")
                .isExpired(PersianDateUtil.JalaliDate(1405, 9, 29))
        )

        val roundTrip = AnnouncementExtras.fromJson(
            debtorsMeta.copy(isPinned = true, targetFloors = listOf(1, 2), readByUnitIds = mapOf("u2" to 123L)).toJson()
        )
        assertTrue(roundTrip.isPinned)
        assertEquals(listOf(1, 2), roundTrip.targetFloors)
        assertEquals(123L, roundTrip.readByUnitIds["u2"])

        val share = buildAnnouncementShareText("برج پارمیس", activeAnnouncement, roundTrip)
        assertTrue(share.contains("برج پارمیس"))
        assertTrue(share.contains("قطعی آب جهت تعمیر پمپ"))
    }

    @Test
    fun announcementEditorDialog_templateAndAudienceAndPinProduceDraft() {
        var result: AnnouncementDraftResult? = null
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MyApplicationTheme {
                    AnnouncementEditorDialog(
                        units = sampleUnits,
                        debtSplits = sampleSplits,
                        onDismiss = {},
                        onSubmit = { result = it }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("announcement_template_water_outage").performScrollTo().performClick()
        composeRule.onNodeWithTag("announcement_audience_DEBTORS").performScrollTo().performClick()
        composeRule.onNodeWithText("شامل ۱ واحد").assertIsDisplayed()
        composeRule.onNodeWithTag("announcement_pin_row").performScrollTo().performClick()
        composeRule.onNodeWithTag("btn_submit_announcement").performClick()

        val draft = result
        assertNotNull(draft)
        assertEquals("قطعی موقت آب جهت تعمیر پمپ", draft?.title)
        assertEquals(AnnouncementAudience.DEBTORS.code, draft?.audienceType)
        assertTrue(draft?.isPinned == true)
    }

    @Test
    fun managerAnnouncementsScreen_supportsArchiveSearchStatsAndDeleteConfirm() {
        var deletedId: String? = null
        val extras = mapOf(
            "a1" to AnnouncementExtras(
                announcementId = "a1",
                isPinned = true,
                readByUnitIds = mapOf("u1" to 100L)
            ),
            "a2" to AnnouncementExtras(
                announcementId = "a2",
                expiresAtJalali = "۱۴۰۰/۰۱/۰۱"
            )
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MyApplicationTheme {
                    ManagerAnnouncementsScreen(
                        announcements = listOf(activeAnnouncement, expiredAnnouncement),
                        onNewAnnouncementClick = {},
                        onDeleteAnnouncement = { deletedId = it },
                        units = sampleUnits,
                        announcementExtras = extras,
                        debtSplits = sampleSplits
                    )
                }
            }
        }

        // Active tab shows active announcement with read progress and pinned icon
        composeRule.onNodeWithTag("announcement_card_a1").assertIsDisplayed()
        composeRule.onNodeWithTag("announcement_pinned_icon_a1").assertIsDisplayed()
        composeRule.onNodeWithText("۱ از ۲ واحد دیده‌اند").assertIsDisplayed()

        // Delete opens confirmation dialog first
        composeRule.onNodeWithTag("btn_delete_announcement_a1").performClick()
        composeRule.onNodeWithTag("announcement_delete_confirm_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_confirm_delete_announcement").performClick()
        assertEquals("a1", deletedId)

        // Archive tab reveals expired announcement
        composeRule.onNodeWithTag("filter_announcement_archived").performClick()
        composeRule.onNodeWithTag("announcement_card_a2").assertIsDisplayed()
    }

    @Test
    fun residentAnnouncementsScreen_filtersAudienceAndAllowsMarkAsRead() {
        var markedReadId: String? = null
        val extras = mapOf(
            "a1" to AnnouncementExtras(announcementId = "a1", audienceType = AnnouncementAudience.ALL.code),
            "a3" to AnnouncementExtras(announcementId = "a3", audienceType = AnnouncementAudience.DEBTORS.code)
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MyApplicationTheme {
                    ManagerAnnouncementsScreen(
                        announcements = listOf(activeAnnouncement, debtorsOnlyAnnouncement),
                        onNewAnnouncementClick = {},
                        onDeleteAnnouncement = {},
                        isReadOnly = true,
                        units = sampleUnits,
                        currentUnit = unitOwnerSettled,
                        announcementExtras = extras,
                        debtSplits = sampleSplits,
                        onMarkAnnouncementRead = { markedReadId = it.id }
                    )
                }
            }
        }

        // Settled owner sees public announcement, NOT debtors-only announcement
        composeRule.onNodeWithTag("announcement_card_a1").assertIsDisplayed()
        composeRule.onNodeWithTag("announcement_card_a3").assertDoesNotExist()
        composeRule.onNodeWithTag("btn_mark_announcement_read_a1").performClick()
        assertEquals("a1", markedReadId)
    }
}
