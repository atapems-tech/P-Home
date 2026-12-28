package com.example

import com.example.data.model.BuildingEntity
import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderScope
import com.example.data.model.RepairOrderStatus
import com.example.data.model.RepairServiceCategory
import com.example.data.model.ServiceOfferEntity
import com.example.data.model.UnitEntity
import com.example.ui.viewmodel.AiTriageUiState
import com.example.ui.viewmodel.AiUiState
import com.example.ui.viewmodel.BuildingAiViewModel
import com.example.ui.viewmodel.FinancialSummary
import com.example.ui.viewmodel.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BuildingAiViewModelTest {

    @Test
    fun `buildBuildingContextSummary includes building offers counts and gates manager financials`() {
        val building = BuildingEntity(
            id = "bld-ai",
            name = "مجتمع پارمیس",
            address = "تهران، جردن",
            totalUnits = 12,
            totalFloors = 6,
            managerPhone = "09120001111"
        )
        val unit = UnitEntity(
            id = "u-5",
            buildingId = "bld-ai",
            unitNumber = 5,
            residentName = "مریم کریمی",
            residentPhone = "09123334455",
            areaSqm = 105.0,
            personCount = 3,
            currentDebt = 450_000L
        )
        val summary = FinancialSummary(
            totalBalance = 15_000_000L,
            totalApprovedIncome = 25_000_000L,
            totalExpenses = 10_000_000L,
            totalOutstandingDebt = 2_400_000L,
            pendingPaymentsCount = 2
        )
        val tickets = listOf(
            MaintenanceTicketEntity(
                id = "t-1",
                buildingId = "bld-ai",
                unitId = "u-5",
                unitNumber = 5,
                residentName = "مریم کریمی",
                title = "نشتی شیر فاضلاب",
                category = "تاسیسات",
                description = "نشتی خفیف در پارکینگ",
                status = "SUBMITTED",
                createdDate = "1403/09/15"
            )
        )
        val orders = listOf(
            RepairOrderEntity(
                id = "o-1",
                buildingId = "bld-ai",
                orderCode = "ORD-101",
                unitId = "common-area",
                unitNumber = 0,
                requestedByName = "مدیر",
                scope = RepairOrderScope.COMMON_AREA,
                serviceCategory = RepairServiceCategory.ELEVATOR,
                title = "سرویس ماهانه آسانسور",
                description = "بازدید دوره‌ای",
                status = RepairOrderStatus.DISPATCHED
            )
        )
        val offers = listOf(
            ServiceOfferEntity(
                id = "off-1",
                buildingId = "bld-ai",
                technicianId = "tech-1",
                technicianName = "مهندس راد",
                technicianPhone = "09127778899",
                title = "سرویس پکیج با ۲۰٪ تخفیف",
                serviceCategory = RepairServiceCategory.HVAC,
                originalPrice = 1_000_000L,
                discountedPrice = 800_000L,
                discountPercent = 20,
                maxRedemptions = 5,
                expiresAt = System.currentTimeMillis() + 86_400_000L,
                isActive = true
            )
        )

        val managerSummary = BuildingAiViewModel.buildBuildingContextSummary(
            role = UserRole.MANAGER,
            building = building,
            currentUnit = null,
            units = listOf(unit),
            summary = summary,
            tickets = tickets,
            repairOrders = orders,
            serviceOffers = offers,
            formatCurrency = { "%,d تومان".format(it) }
        )
        assertTrue(managerSummary.contains("مجتمع پارمیس"))
        assertTrue(managerSummary.contains("خلاصه مالی:"))
        assertTrue(managerSummary.contains("تیکت‌های باز: 1"))
        assertTrue(managerSummary.contains("سفارش‌های تعمیر فعال: 1"))
        assertTrue(managerSummary.contains("سرویس پکیج با ۲۰٪ تخفیف"))

        val residentSummary = BuildingAiViewModel.buildBuildingContextSummary(
            role = UserRole.RESIDENT,
            building = building,
            currentUnit = unit,
            units = listOf(unit),
            summary = summary,
            tickets = tickets,
            repairOrders = orders,
            serviceOffers = offers,
            formatCurrency = { "%,d تومان".format(it) }
        )
        assertTrue(residentSummary.contains("واحد انتخاب‌شده: واحد 5"))
        assertFalse(residentSummary.contains("خلاصه مالی:"))
    }

    @Test
    fun `analyzeIssueTriage rejects blank descriptions with transparent error state`() {
        val aiVm = BuildingAiViewModel()
        assertEquals(AiUiState.Idle, aiVm.chatUiState.value)
        assertEquals(AiTriageUiState.Idle, aiVm.triageUiState.value)

        aiVm.analyzeIssueTriage("   ", "context")
        assertTrue(aiVm.triageUiState.value is AiTriageUiState.Error)

        aiVm.resetTriage()
        assertEquals(AiTriageUiState.Idle, aiVm.triageUiState.value)

        aiVm.clearChat()
        assertEquals(AiUiState.Idle, aiVm.chatUiState.value)
        assertTrue(aiVm.messages.value.isEmpty())
    }
}
