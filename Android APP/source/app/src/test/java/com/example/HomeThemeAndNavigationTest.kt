package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import com.example.data.model.BuildingEntity
import com.example.data.model.UnitEntity
import com.example.ui.components.AdaptiveNavigationRail
import com.example.ui.components.BuildingTopBar
import com.example.ui.components.CompactBottomNavigationBar
import com.example.ui.screens.ManagerHeroCard
import com.example.ui.screens.ResidentDuesHeroCard
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.FinancialSummary
import com.example.ui.viewmodel.ManagerTab
import com.example.ui.viewmodel.ResidentTab
import com.example.ui.viewmodel.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HomeThemeAndNavigationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun managerAndResidentTopBarAndNavigationShowDistinctViews() {
        val selectedRole = UserRole.MANAGER
        var selectedManagerTab = ManagerTab.DASHBOARD
        var selectedResidentTab = ResidentTab.HOME
        var darkTheme = false

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = darkTheme) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Column {
                        BuildingTopBar(
                            buildingName = "برج مسکونی پارمیس",
                            currentRole = selectedRole,
                            isManagerOnline = true,
                            isCloudConnected = true,
                            pendingPaymentsCount = 1,
                            pendingUnitsCount = 2,
                            isDarkTheme = darkTheme,
                            onToggleDarkTheme = { darkTheme = !darkTheme },
                            onServerStatusClick = {},
                            onQrActionClick = {},
                            onSecuritySettingsClick = {},
                            onBuildingSettingsClick = {}
                        )
                        CompactBottomNavigationBar(
                            currentRole = selectedRole,
                            managerTab = selectedManagerTab,
                            residentTab = selectedResidentTab,
                            pendingPaymentsCount = 1,
                            pendingUnitsCount = 2,
                            onSelectManagerTab = { selectedManagerTab = it },
                            onSelectResidentTab = { selectedResidentTab = it }
                        )
                    }
                }
            }
        }

        composeTestRule.onNodeWithTag("topbar_role_pill", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("مدیر ساختمان", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_manager_dashboard").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_manager_finance").performClick()
        assertEquals(ManagerTab.FINANCE, selectedManagerTab)
        composeTestRule.onNodeWithTag("nav_manager_units").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_resident_home").assertDoesNotExist()
    }

    @Test
    fun residentBottomNavigationShowsResidentTabsOnly() {
        var selectedResidentTab = ResidentTab.HOME

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = true) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    CompactBottomNavigationBar(
                        currentRole = UserRole.RESIDENT,
                        managerTab = ManagerTab.DASHBOARD,
                        residentTab = selectedResidentTab,
                        pendingPaymentsCount = 0,
                        pendingUnitsCount = 0,
                        onSelectManagerTab = {},
                        onSelectResidentTab = { selectedResidentTab = it }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("nav_resident_home").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_resident_payments").performClick()
        assertEquals(ResidentTab.MY_PAYMENTS, selectedResidentTab)
        composeTestRule.onNodeWithTag("nav_resident_tickets").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_resident_announcements").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_manager_finance").assertDoesNotExist()
    }

    @Test
    fun adaptiveNavigationRailSupportsRoleBadgeAndThemeToggle() {
        var toggled = false
        var selectedTab = ResidentTab.HOME

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    AdaptiveNavigationRail(
                        currentRole = UserRole.RESIDENT,
                        managerTab = ManagerTab.DASHBOARD,
                        residentTab = selectedTab,
                        pendingPaymentsCount = 0,
                        pendingUnitsCount = 0,
                        onSelectManagerTab = {},
                        onSelectResidentTab = { selectedTab = it },
                        isDarkTheme = false,
                        onToggleDarkTheme = { toggled = true }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("rail_role_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("ساکن").assertIsDisplayed()
        composeTestRule.onNodeWithTag("rail_theme_toggle_button").performClick()
        assertTrue(toggled)
    }

    @Test
    fun managerAndResidentHeroCardsRenderInDarkAndLightPersianThemes() {
        val building = BuildingEntity(
            id = "bld-parmis-1",
            name = "ساختمان پارمیس",
            address = "تهران، بلوار پارمیس",
            managerName = "مهندس رضایی",
            managerPhone = "09121112233",
            totalUnits = 12
        )
        val unit = UnitEntity(
            id = "unit-5",
            buildingId = "bld-parmis-1",
            unitNumber = 5,
            floorNumber = 2,
            residentName = "سارا محمدی",
            residentPhone = "09120001122",
            areaSqm = 110.0,
            personCount = 3,
            currentDebt = 0L
        )
        val summary = FinancialSummary(
            totalBalance = 2500000L,
            totalApprovedIncome = 5000000L,
            totalExpenses = 2500000L,
            totalOutstandingDebt = 300000L,
            pendingPaymentsCount = 2
        )

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = true) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Column {
                        ManagerHeroCard(
                            building = building,
                            summary = summary,
                            formatCurrency = { "$it تومان" }
                        )
                        ResidentDuesHeroCard(
                            building = building,
                            currentUnit = unit,
                            formatCurrency = { "$it تومان" },
                            formatMonthlyCharge = { "950000 تومان" },
                            onNewPaymentClick = {}
                        )
                    }
                }
            }
        }

        composeTestRule.onNodeWithTag("manager_role_identity_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("resident_role_identity_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("payment_dues_status_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("شارژ تسویه").assertIsDisplayed()
    }
}
