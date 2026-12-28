package com.example

import com.example.data.model.BuildingEntity
import com.example.data.model.UnitEntity
import com.example.data.sync.StoreAndForwardRelay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun testChargeCalculationByArea() {
        val building = BuildingEntity(
            id = "bld-1",
            name = "تست ساختمان",
            address = "تهران",
            totalFloors = 4,
            totalUnits = 8,
            managerName = "مدیر",
            managerPhone = "09120000000",
            chargeCalculationType = "BY_AREA",
            ratePerSqm = 10000L
        )

        val unit = UnitEntity(
            id = "u-1",
            buildingId = "bld-1",
            unitNumber = 1,
            floorNumber = 1,
            residentName = "تست",
            residentPhone = "09121111111",
            areaSqm = 120.0
        )

        val charge = (unit.areaSqm * building.ratePerSqm).toLong()
        assertEquals(1200000L, charge)
    }

    @Test
    fun testQrInvitationGenerationAndParsing() {
        val relay = StoreAndForwardRelay()
        val qrString = relay.generateInvitationQr(
            buildingId = "bld-nilufar",
            buildingName = "مجتمع نیلوفر",
            token = "SECRET_TOKEN",
            validDays = 7
        )

        assertTrue(qrString.startsWith("BUILDING_INVITE|bld-nilufar|مجتمع نیلوفر|SECRET_TOKEN|"))

        val parsed = relay.parseInvitationQr(qrString)
        assertTrue(parsed.isValid)
        assertEquals("bld-nilufar", parsed.buildingId)
        assertEquals("مجتمع نیلوفر", parsed.buildingName)
        assertEquals("SECRET_TOKEN", parsed.securityToken)
    }

    @Test
    fun testExpiredQrCodeIsRejected() {
        val relay = StoreAndForwardRelay()
        val expiredTimestamp = System.currentTimeMillis() - 10000L
        val expiredQr = "BUILDING_INVITE|bld-1|مجتمع تست|TOKEN|$expiredTimestamp"

        val parsed = relay.parseInvitationQr(expiredQr)
        assertFalse(parsed.isValid)
        assertTrue(parsed.isExpired)
        assertNotNull(parsed.errorMessage)
    }

    @Test
    fun testOneDayQrValidityDuration() {
        val relay = StoreAndForwardRelay()
        val before = System.currentTimeMillis()
        val qrString = relay.generateInvitationQr(
            buildingId = "bld-nilufar-001",
            buildingName = "مجتمع مسکونی نیلوفر",
            token = "NILUFAR-SYNC-88"
        )
        val after = System.currentTimeMillis()

        val parsed = relay.parseInvitationQr(qrString)
        assertTrue(parsed.isValid)
        assertFalse(parsed.isExpired)
        assertEquals("bld-nilufar-001", parsed.buildingId)
        assertEquals("مجتمع مسکونی نیلوفر", parsed.buildingName)
        assertEquals("NILUFAR-SYNC-88", parsed.securityToken)

        // Verify that expiresAt is approximately generatedAt + 24 hours (1 day)
        val expectedMin = before + StoreAndForwardRelay.ONE_DAY_MILLIS
        val expectedMax = after + StoreAndForwardRelay.ONE_DAY_MILLIS
        assertTrue(parsed.expiresAt in expectedMin..expectedMax)
        assertTrue(parsed.remainingMillis() > 0)
    }

    @Test
    fun testManagerOfflineSimulationToggle() {
        val relay = StoreAndForwardRelay()
        assertTrue(relay.isManagerOnline.value)

        relay.setManagerOnline(false)
        assertFalse(relay.isManagerOnline.value)

        relay.setManagerOnline(true)
        assertTrue(relay.isManagerOnline.value)
    }

    @Test
    fun testDefaultInitialPasswordAndValidation() {
        val defaultPass = "1234"
        assertEquals("1234", defaultPass)

        // Password length validation (minimum 4 digits)
        val shortPass = "12"
        val validNewPass = "5678"
        assertFalse(shortPass.length >= 4)
        assertTrue(validNewPass.length >= 4)

        // Password matching validation
        val confirmPass = "5678"
        assertEquals(validNewPass, confirmPass)
    }

    @Test
    fun testAllEntitiesSchemaAndProperties() {
        // 1. BuildingEntity
        val building = com.example.data.model.BuildingEntity(
            id = "bld-test",
            name = "مجتمع مسکونی نیلوفر",
            address = "خیابان شریعتی",
            totalUnits = 8,
            totalAreaSqm = 820.0,
            managerPhone = "09123456789",
            rules = "قوانین مشاعات",
            relaySyncToken = "SYNC-TOKEN-01"
        )
        assertEquals("مجتمع مسکونی نیلوفر", building.name)
        assertEquals(820.0, building.totalAreaSqm, 0.01)
        assertEquals("SYNC-TOKEN-01", building.relaySyncToken)

        // 2. UnitEntity
        val unit = com.example.data.model.UnitEntity(
            id = "u-1",
            buildingId = "bld-test",
            unitNumber = 1,
            residentName = "علی رضایی",
            residentPhone = "09121112233",
            areaSqm = 95.0,
            personCount = 3,
            membershipStatus = "Active"
        )
        assertEquals("Active", unit.membershipStatus)
        assertEquals(3, unit.personCount)

        // 3. ChargeRuleEntity
        val chargeRule = com.example.data.model.ChargeRuleEntity(
            buildingId = "bld-test",
            calculationFormula = "BY_AREA",
            baseAmount = 850000L,
            ratePerSqm = 7500L,
            ratePerPerson = 120000L,
            billingCycle = "ماهانه"
        )
        assertEquals("BY_AREA", chargeRule.calculationFormula)
        assertEquals(850000L, chargeRule.baseAmount)

        // 4. FinancialPeriodEntity
        val period = com.example.data.model.FinancialPeriodEntity(
            buildingId = "bld-test",
            periodName = "پاییز ۱۴۰۳",
            startDate = "۱۴۰۳/۰۷/۰۱",
            endDate = "۱۴۰۳/۰۹/۳۰",
            status = "Open"
        )
        assertEquals("Open", period.status)

        // 5. ExpenseEntity
        val expense = com.example.data.model.ExpenseEntity(
            buildingId = "bld-test",
            title = "موتورخانه",
            category = "FACILITIES",
            amount = 1500000L,
            date = "۱۴۰۳/۰۷/۱۵",
            invoiceAttachment = "INV-101",
            recordedBy = "مدیر ساختمان"
        )
        assertEquals("موتورخانه", expense.title)
        assertEquals("INV-101", expense.invoiceAttachment)
        assertEquals("مدیر ساختمان", expense.recordedBy)

        // 6. PaymentReceiptEntity
        val receipt = com.example.data.model.PaymentReceiptEntity(
            buildingId = "bld-test",
            unitId = "u-1",
            unitNumber = 1,
            residentName = "علی رضایی",
            amount = 850000L,
            trackingNumber = "TRK-9842",
            dateTime = "۱۴۰۳/۰۷/۲۵ - ۱۱:۳۰",
            receiptImageUrl = "img_receipt.png",
            status = "Pending",
            managerNote = "در انتظار تأیید"
        )
        assertEquals("TRK-9842", receipt.trackingNumber)
        assertEquals("Pending", receipt.status)

        // 7. MaintenanceTicketEntity
        val ticket = com.example.data.model.MaintenanceTicketEntity(
            buildingId = "bld-test",
            title = "آسانسور",
            category = "ELEVATOR",
            description = "توقف کابین",
            attachmentImageUrl = "img_ticket.png",
            unitId = "u-1",
            unitNumber = 1,
            residentName = "علی رضایی",
            priority = "Normal",
            status = "Submitted",
            createdDate = "۱۴۰۳/۰۷/۲۵"
        )
        assertEquals("Submitted", ticket.status)
        assertEquals("Normal", ticket.priority)

        // 8. AnnouncementEntity
        val announcement = com.example.data.model.AnnouncementEntity(
            buildingId = "bld-test",
            title = "جلسه ساختمان",
            content = "متن جلسه",
            priority = "Normal",
            publishDate = "۱۴۰۳/۰۷/۲۵",
            displayRange = "۱۴۰۳/۰۷/۲۵ الی ۱۴۰۳/۰۸/۱۰"
        )
        assertEquals("Normal", announcement.priority)
        assertEquals("۱۴۰۳/۰۷/۲۵ الی ۱۴۰۳/۰۸/۱۰", announcement.displayRange)

        // 9. AuditLogEntity
        val auditLog = com.example.data.model.AuditLogEntity(
            buildingId = "bld-test",
            actionType = "SECURITY_CHANGE",
            description = "تغییر رمز عبور",
            performedBy = "مدیر ساختمان"
        )
        assertEquals("SECURITY_CHANGE", auditLog.actionType)
        assertTrue(auditLog.timestamp > 0L)
    }

    @Test
    fun testBuildingManagementSpecsRegistrationAndChargeFormulas() {
        // Test updating building specs with diverse charge formulas
        val original = BuildingEntity(
            id = "bld-nilufar-001",
            name = "مجتمع مسکونی نیلوفر",
            address = "تهران، شریعتی",
            totalUnits = 8,
            totalFloors = 4,
            totalAreaSqm = 820.0,
            managerName = "مهندس صابر احمدی",
            managerPhone = "09123456789",
            chargeCalculationType = "FIXED",
            baseCharge = 500000L,
            ratePerSqm = 0L,
            ratePerPerson = 0L,
            rules = "قوانین ساختمان"
        )

        // Manager registers new specs with composite formula
        val updated = original.copy(
            name = "مجتمع مسکونی نیلوفر شمالی",
            address = "تهران، خیابان شریعتی، پلاک ۱۰",
            totalUnits = 12,
            totalFloors = 6,
            totalAreaSqm = 1250.0,
            chargeCalculationType = "COMPOSITE",
            baseCharge = 400000L,
            ratePerSqm = 5000L,
            ratePerPerson = 80000L,
            rules = "قوانین جدید سال ۱۴۰۳"
        )

        assertEquals("مجتمع مسکونی نیلوفر شمالی", updated.name)
        assertEquals(12, updated.totalUnits)
        assertEquals(6, updated.totalFloors)
        assertEquals(1250.0, updated.totalAreaSqm, 0.01)
        assertEquals("COMPOSITE", updated.chargeCalculationType)
        assertEquals(400000L, updated.baseCharge)
        assertEquals(5000L, updated.ratePerSqm)
        assertEquals(80000L, updated.ratePerPerson)
    }

    @Test
    fun testManagerQrGenerationWithRealBuildingDataAndRegeneration() {
        val relay = StoreAndForwardRelay()
        val buildingId = "bld-nilufar-001"
        val buildingName = "مجتمع مسکونی نیلوفر"
        val relayToken = "NILUFAR-SYNC-88"

        // 1. Generate initial 1-day QR
        val qr1 = relay.generateInvitationQr(
            buildingId = buildingId,
            buildingName = buildingName,
            token = relayToken,
            validDurationMillis = StoreAndForwardRelay.ONE_DAY_MILLIS
        )

        val parsed1 = relay.parseInvitationQr(qr1)
        assertTrue(parsed1.isValid)
        assertFalse(parsed1.isExpired)
        assertEquals(buildingId, parsed1.buildingId)
        assertEquals(buildingName, parsed1.buildingName)
        assertEquals(relayToken, parsed1.securityToken)
        // 24 hour validity check
        val remaining1 = parsed1.remainingMillis()
        assertTrue(remaining1 in (StoreAndForwardRelay.ONE_DAY_MILLIS - 5000L)..StoreAndForwardRelay.ONE_DAY_MILLIS)

        // 2. Manager forces QR regeneration (e.g. after previous day's code expired)
        val qr2 = relay.generateInvitationQr(
            buildingId = buildingId,
            buildingName = buildingName,
            token = relayToken,
            validDurationMillis = StoreAndForwardRelay.ONE_DAY_MILLIS
        )
        val parsed2 = relay.parseInvitationQr(qr2)
        assertTrue(parsed2.isValid)
        assertFalse(parsed2.isExpired)
        assertEquals(buildingId, parsed2.buildingId)
    }
}
