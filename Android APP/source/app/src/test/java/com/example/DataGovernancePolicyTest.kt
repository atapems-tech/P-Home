package com.example

import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderStatus
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.ServiceOfferEntity
import com.example.data.model.TechnicianEntity
import com.example.data.model.UnitEntity
import com.example.data.security.AccessEntitlement
import com.example.data.security.AccessLockReason
import com.example.data.security.ContactGrant
import com.example.data.security.DataAccessPolicyEngine
import com.example.data.security.DataGovernancePolicy
import com.example.ui.viewmodel.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DataGovernancePolicyTest {

    private val policy = DataGovernancePolicy(
        requireRegistrationFeeForOffers = true,
        requireRegistrationFeeForTechPhone = true,
        requireActiveOrderForTechPhone = true,
        registrationFeeAmount = 500_000L,
        postOrderContactGraceHours = 48,
        hideOtherUnitsPiiFromResidents = true
    )

    private val techA = TechnicianEntity(
        id = "tech-a",
        buildingId = "b-1",
        fullName = "علی رضایی",
        phoneNumber = "09123456742",
        specialtiesCsv = "PLUMBING"
    )

    private val techB = TechnicianEntity(
        id = "tech-b",
        buildingId = "b-1",
        fullName = "حسین کریمی",
        phoneNumber = "09359876511",
        specialtiesCsv = "ELECTRICAL"
    )

    private val offerA = ServiceOfferEntity(
        id = "offer-a",
        buildingId = "b-1",
        technicianId = techA.id,
        technicianName = techA.fullName,
        technicianPhone = techA.phoneNumber,
        title = "سرویس فصلی پکیج",
        serviceCategory = "HEATING",
        originalPrice = 1_200_000L,
        discountedPrice = 840_000L,
        discountPercent = 30,
        promoCode = "PHOME30",
        maxRedemptions = 5
    )

    @Test
    fun unpaidResidentIsLockedFromTechPhoneAndOfferDetails() {
        val phoneEval = DataAccessPolicyEngine.evaluateTechnicianPhoneAccess(
            role = UserRole.RESIDENT,
            currentUnitId = "unit-1",
            currentTechnicianId = "",
            technician = techA,
            policy = policy,
            entitlements = emptyMap(),
            repairOrders = emptyList(),
            contactGrants = emptyMap()
        )
        assertFalse(phoneEval.isAllowed)
        assertEquals(AccessLockReason.REGISTRATION_FEE_REQUIRED, phoneEval.reason)

        val offerEval = DataAccessPolicyEngine.evaluateServiceOfferAccess(
            role = UserRole.RESIDENT,
            currentUnitId = "unit-1",
            currentTechnicianId = "",
            offer = offerA,
            policy = policy,
            entitlements = emptyMap()
        )
        assertFalse(offerEval.isAllowed)
        assertEquals(AccessLockReason.REGISTRATION_FEE_REQUIRED, offerEval.reason)
    }

    @Test
    fun paidResidentUnlocksOfferButNeedsActiveOrderForTechPhone() {
        val entitlements = mapOf(
            "unit-1" to AccessEntitlement(
                unitId = "unit-1",
                registrationFeePaid = true,
                approvedAt = 1_000L
            )
        )

        val offerEval = DataAccessPolicyEngine.evaluateServiceOfferAccess(
            role = UserRole.RESIDENT,
            currentUnitId = "unit-1",
            currentTechnicianId = "",
            offer = offerA,
            policy = policy,
            entitlements = entitlements
        )
        assertTrue(offerEval.isAllowed)

        val phoneEval = DataAccessPolicyEngine.evaluateTechnicianPhoneAccess(
            role = UserRole.RESIDENT,
            currentUnitId = "unit-1",
            currentTechnicianId = "",
            technician = techA,
            policy = policy,
            entitlements = entitlements,
            repairOrders = emptyList(),
            contactGrants = emptyMap()
        )
        assertFalse(phoneEval.isAllowed)
        assertEquals(AccessLockReason.ACTIVE_ORDER_REQUIRED, phoneEval.reason)
    }

    @Test
    fun paidResidentWithActiveOrderUnlocksOnlyAssignedTechnicianPhone() {
        val now = 1_700_000_000_000L
        val entitlements = mapOf(
            "unit-1" to AccessEntitlement(unitId = "unit-1", registrationFeePaid = true)
        )
        val activeOrder = RepairOrderEntity(
            id = "order-1",
            buildingId = "b-1",
            orderCode = "RO-101",
            unitId = "unit-1",
            unitNumber = 1,
            requestedByName = "ساکن واحد ۱",
            scope = "PRIVATE_UNIT",
            serviceCategory = "PLUMBING",
            title = "نشتی لوله آشپزخانه",
            description = "بررسی زیر سینک",
            status = RepairOrderStatus.DISPATCHED,
            technicianName = techA.fullName,
            technicianPhone = techA.phoneNumber,
            updatedTimestamp = now
        )

        val evalTechA = DataAccessPolicyEngine.evaluateTechnicianPhoneAccess(
            role = UserRole.RESIDENT,
            currentUnitId = "unit-1",
            currentTechnicianId = "",
            technician = techA,
            policy = policy,
            entitlements = entitlements,
            repairOrders = listOf(activeOrder),
            contactGrants = emptyMap(),
            nowMs = now
        )
        assertTrue(evalTechA.isAllowed)

        val evalTechB = DataAccessPolicyEngine.evaluateTechnicianPhoneAccess(
            role = UserRole.RESIDENT,
            currentUnitId = "unit-1",
            currentTechnicianId = "",
            technician = techB,
            policy = policy,
            entitlements = entitlements,
            repairOrders = listOf(activeOrder),
            contactGrants = emptyMap(),
            nowMs = now
        )
        assertFalse(evalTechB.isAllowed)
        assertEquals(AccessLockReason.ACTIVE_ORDER_REQUIRED, evalTechB.reason)
    }

    @Test
    fun completedOrderExpiresAfterGraceHoursAndCancelledOrderLocksImmediately() {
        val baseTime = 1_700_000_000_000L
        val entitlements = mapOf(
            "unit-1" to AccessEntitlement(unitId = "unit-1", registrationFeePaid = true)
        )
        val completedOrder = RepairOrderEntity(
            id = "order-done",
            buildingId = "b-1",
            orderCode = "RO-202",
            unitId = "unit-1",
            unitNumber = 1,
            requestedByName = "ساکن واحد ۱",
            scope = "PRIVATE_UNIT",
            serviceCategory = "PLUMBING",
            title = "تعمیر شیر",
            description = "",
            status = RepairOrderStatus.COMPLETED,
            technicianName = techA.fullName,
            technicianPhone = techA.phoneNumber,
            updatedTimestamp = baseTime
        )

        // Within 48h grace window
        assertTrue(
            DataAccessPolicyEngine.evaluateOrderTechnicianPhoneAccess(
                role = UserRole.RESIDENT,
                currentUnitId = "unit-1",
                order = completedOrder,
                policy = policy,
                entitlements = entitlements,
                contactGrants = emptyMap(),
                nowMs = baseTime + (24L * 3_600_000L)
            ).isAllowed
        )

        // After 48h grace window
        assertFalse(
            DataAccessPolicyEngine.evaluateOrderTechnicianPhoneAccess(
                role = UserRole.RESIDENT,
                currentUnitId = "unit-1",
                order = completedOrder,
                policy = policy,
                entitlements = entitlements,
                contactGrants = emptyMap(),
                nowMs = baseTime + (49L * 3_600_000L)
            ).isAllowed
        )

        val cancelledOrder = completedOrder.copy(status = RepairOrderStatus.CANCELLED)
        assertFalse(
            DataAccessPolicyEngine.evaluateOrderTechnicianPhoneAccess(
                role = UserRole.RESIDENT,
                currentUnitId = "unit-1",
                order = cancelledOrder,
                policy = policy,
                entitlements = entitlements,
                contactGrants = emptyMap(),
                nowMs = baseTime
            ).isAllowed
        )
    }

    @Test
    fun managerHasFullAccessAndResidentPiiIsSanitizedForOtherUnits() {
        val otherUnit = UnitEntity(
            id = "unit-2",
            buildingId = "b-1",
            unitNumber = 2,
            residentName = "سارا محمدی",
            residentPhone = "09120001122",
            areaSqm = 110.0,
            currentDebt = 2_400_000L,
            secretAccessKey = "SECRET99"
        )
        val otherResident = ResidentInfoEntity(
            id = "res-2",
            buildingId = "b-1",
            unitId = "unit-2",
            unitNumber = 2,
            fullName = "سارا محمدی",
            phoneNumber = "09120001122",
            nationalId = "0012345678",
            emergencyContact = "09129998877",
            vehiclePlate = "11ب222-ایران33"
        )

        val managerTechEval = DataAccessPolicyEngine.evaluateTechnicianPhoneAccess(
            role = UserRole.MANAGER,
            currentUnitId = "",
            currentTechnicianId = "",
            technician = techA,
            policy = policy,
            entitlements = emptyMap(),
            repairOrders = emptyList(),
            contactGrants = emptyMap()
        )
        assertTrue(managerTechEval.isAllowed)

        val sanitizedUnit = DataAccessPolicyEngine.sanitizeUnitForRole(otherUnit, UserRole.RESIDENT, "unit-1", policy)
        assertEquals("", sanitizedUnit.residentPhone)
        assertEquals(0L, sanitizedUnit.currentDebt)
        assertEquals("", sanitizedUnit.secretAccessKey)

        val sanitizedResident = DataAccessPolicyEngine.sanitizeResidentForRole(otherResident, UserRole.RESIDENT, 1, policy)
        assertEquals("", sanitizedResident.phoneNumber)
        assertEquals("", sanitizedResident.nationalId)
        assertEquals("", sanitizedResident.emergencyContact)
        assertEquals("", sanitizedResident.vehiclePlate)

        val ownResident = DataAccessPolicyEngine.sanitizeResidentForRole(otherResident, UserRole.RESIDENT, 2, policy)
        assertEquals("09120001122", ownResident.phoneNumber)
    }

    @Test
    fun maskingPublicEmergencyAndRegistrationFeeDetectionWorkCorrectly() {
        assertEquals("۰۹۱۲ ••• •• ۴۲", DataAccessPolicyEngine.maskPhoneNumberPersian("09123456742"))
        assertEquals("••••••", DataAccessPolicyEngine.maskPromoCode("PHOME30"))
        assertTrue(DataAccessPolicyEngine.isPublicEmergencyNumber("125"))
        assertTrue(DataAccessPolicyEngine.isPublicEmergencyNumber("۱۱۰"))
        assertFalse(DataAccessPolicyEngine.isPublicEmergencyNumber("09123456742"))

        val regPayment = PaymentReceiptEntity(
            id = "pay-reg",
            buildingId = "b-1",
            unitId = "unit-1",
            unitNumber = 1,
            residentName = "مهدی",
            amount = 500_000L,
            trackingNumber = "12345678",
            status = "Approved",
            paymentMethod = DataAccessPolicyEngine.PAYMENT_METHOD_REGISTRATION_FEE,
            note = DataAccessPolicyEngine.REGISTRATION_FEE_NOTE_TAG
        )
        assertTrue(DataAccessPolicyEngine.isRegistrationFeePayment(regPayment))
        assertTrue(
            DataAccessPolicyEngine.isRegistrationFeeApprovedForUnit(
                unitId = "unit-1",
                entitlements = emptyMap(),
                payments = listOf(regPayment)
            )
        )
        val grant = ContactGrant(
            orderId = "o-1",
            unitId = "unit-1",
            technicianId = "tech-a",
            isActive = true,
            expiresAt = 5000L
        )
        assertTrue(grant.isValidAt(4000L))
        assertFalse(grant.isValidAt(6000L))
    }
}
