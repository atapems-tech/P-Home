package com.example

import com.example.data.model.ResidentProfile
import com.example.data.sync.StoreAndForwardRelay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * تست‌های واحد تولید کد QR اختصاصی ساکن در پروفایل Firestore و اعتبارسنجی اسکنر مدیر
 */
class ResidentAccessQrAndScannerTest {

    private val relay = StoreAndForwardRelay()

    @Test
    fun testGenerateAndParseResidentAccessQr() {
        val buildingId = "bld-nilufar-001"
        val unitNumber = 1
        val userId = "user-resident-1"
        val residentName = "علی رضایی"
        val now = System.currentTimeMillis()

        // 1. تولید کد QR اختصاصی دسترسی ساکن
        val qrPayload = relay.generateResidentAccessQr(
            buildingId = buildingId,
            unitNumber = unitNumber,
            userId = userId,
            residentName = residentName,
            accessSecret = "SEC-KEY-9988",
            generatedAt = now
        )

        assertTrue(qrPayload.startsWith("RESIDENT_ACCESS"))
        assertTrue(qrPayload.contains(buildingId))
        assertTrue(qrPayload.contains(userId))
        assertTrue(qrPayload.contains(residentName))

        // 2. تجزیه کد و اعتبارسنجی
        val parsed = relay.parseResidentAccessQr(qrPayload)
        assertTrue(parsed.isValid)
        assertEquals(buildingId, parsed.buildingId)
        assertEquals(unitNumber, parsed.unitNumber)
        assertEquals(userId, parsed.userId)
        assertEquals(residentName, parsed.residentName)
        assertEquals("SEC-KEY-9988", parsed.accessSecret)
        assertEquals(now, parsed.generatedAt)
    }

    @Test
    fun testMalformedResidentQrIsRejected() {
        val invalidCode = "INVALID_QR_CODE_12345"
        val parsed = relay.parseResidentAccessQr(invalidCode)

        assertFalse(parsed.isValid)
        assertNotNull(parsed.errorMessage)
        assertTrue(parsed.errorMessage!!.contains("نامعتبر"))
    }

    @Test
    fun testResidentProfileFirestoreSchemaWithQrCode() {
        val now = System.currentTimeMillis()
        val profile = ResidentProfile(
            userId = "user-test-42",
            name = "سارا کریمی",
            phone = "09123334455",
            unitId = "unit-3",
            unitNumber = 3,
            buildingId = "bld-nilufar-001",
            role = "RESIDENT",
            qrAccessCode = "RESIDENT_ACCESS|bld-nilufar-001|3|user-test-42|سارا کریمی|SEC-12345|$now",
            qrGeneratedAt = now
        )

        assertEquals("user-test-42", profile.userId)
        assertEquals("RESIDENT", profile.role)
        assertTrue(profile.qrAccessCode.startsWith("RESIDENT_ACCESS"))
        assertEquals(now, profile.qrGeneratedAt)

        val map = profile.toMap()
        assertEquals("user-test-42", map["userId"])
        assertEquals("RESIDENT", map["role"])
        assertEquals(profile.qrAccessCode, map["qrAccessCode"])
        assertEquals(now, map["qrGeneratedAt"])
    }

    @Test
    fun testVisitorPassVsResidentPassDifferentiation() {
        val visitorPayload = relay.generateVisitorPassQr(
            buildingId = "bld-nilufar-001",
            passCode = "VP-1234",
            unitNumber = 2,
            visitorName = "احمد سهرابی",
            purpose = "GUEST"
        )

        val residentPayload = relay.generateResidentAccessQr(
            buildingId = "bld-nilufar-001",
            unitNumber = 2,
            userId = "user-resident-2",
            residentName = "محمد حسینی"
        )

        assertTrue(visitorPayload.startsWith("VISITOR_PASS"))
        assertTrue(residentPayload.startsWith("RESIDENT_ACCESS"))

        // Visitor parser should succeed for visitor payload
        val parsedVisitor = relay.parseVisitorPassQr(visitorPayload)
        assertTrue(parsedVisitor.isValid)
        assertEquals("VP-1234", parsedVisitor.passCode)

        // Resident parser should succeed for resident payload
        val parsedResident = relay.parseResidentAccessQr(residentPayload)
        assertTrue(parsedResident.isValid)
        assertEquals("محمد حسینی", parsedResident.residentName)
    }
}
