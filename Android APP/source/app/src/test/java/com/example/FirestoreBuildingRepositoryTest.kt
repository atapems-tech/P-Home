package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.BuildingEntity
import com.example.data.model.FirestoreBuilding
import com.example.data.model.FirestoreBuildingUnit
import com.example.data.model.ManagerProfile
import com.example.data.model.ManagerRecord
import com.example.data.model.ResidentProfile
import com.example.data.model.ResidentRecord
import com.example.data.model.UnitEntity
import com.example.data.repository.FirestoreBuildingRepository
import com.example.util.OperationType
import com.example.util.handleFirestoreError
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class FirestoreBuildingRepositoryTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun testFirestoreBuildingSchemaAndConversion() {
        val originalEntity = BuildingEntity(
            id = "bld-test-001",
            name = "برج نیلوفر",
            address = "تهران، سعادت‌آباد، خیابان سرو",
            totalUnits = 24,
            totalAreaSqm = 2400.0,
            managerPhone = "09121112233",
            rules = "قوانین مشاعات",
            relaySyncToken = "relay-token-12",
            totalFloors = 6,
            managerName = "صابر احمدی",
            baseCharge = 950000L
        )

        val firestoreBuilding = FirestoreBuilding.fromBuildingEntity(originalEntity)
        assertEquals("bld-test-001", firestoreBuilding.id)
        assertEquals("برج نیلوفر", firestoreBuilding.name)
        assertEquals(24, firestoreBuilding.totalUnits)
        assertEquals(6, firestoreBuilding.totalFloors)
        assertEquals(2400.0, firestoreBuilding.totalAreaSqm, 0.01)
        assertEquals("09121112233", firestoreBuilding.managerPhone)
        assertEquals("صابر احمدی", firestoreBuilding.managerName)
        assertEquals(950000L, firestoreBuilding.baseCharge)

        val map = firestoreBuilding.toMap()
        assertFalse(map.containsKey("id"))
        assertEquals("برج نیلوفر", map["name"])
        assertEquals(24, map["totalUnits"])
        assertEquals(950000L, map["baseCharge"])

        val convertedEntity = firestoreBuilding.toBuildingEntity()
        assertEquals(originalEntity.id, convertedEntity.id)
        assertEquals(originalEntity.name, convertedEntity.name)
        assertEquals(originalEntity.totalUnits, convertedEntity.totalUnits)
        assertEquals(originalEntity.totalAreaSqm, convertedEntity.totalAreaSqm, 0.01)
    }

    @Test
    fun testFirestoreBuildingUnitSchemaAndMapping() {
        val unitEntity = UnitEntity(
            id = "unit-302-id",
            buildingId = "bld-test-001",
            unitNumber = 302,
            residentName = "رضا محمدی",
            residentPhone = "09129998877",
            areaSqm = 110.0,
            personCount = 4,
            membershipStatus = "Active",
            floorNumber = 3,
            currentDebt = 500000L
        )

        val firestoreUnit = FirestoreBuildingUnit.fromUnitEntity(unitEntity, creatorId = "AdminUser")
        assertEquals("unit-302-id", firestoreUnit.id)
        assertEquals("bld-test-001", firestoreUnit.buildingId)
        assertEquals(302, firestoreUnit.unitNumber)
        assertEquals("رضا محمدی", firestoreUnit.residentName)
        assertEquals("09129998877", firestoreUnit.residentPhone)
        assertEquals(110.0, firestoreUnit.areaSqm, 0.01)
        assertEquals("AdminUser", firestoreUnit.createdBy)

        val map = firestoreUnit.toMap()
        assertEquals(302, map["unitNumber"])
        assertEquals("رضا محمدی", map["residentName"])
        assertEquals("Active", map["membershipStatus"])
        assertEquals(500000L, map["currentDebt"])

        val entityFromUnit = firestoreUnit.toUnitEntity()
        assertEquals(unitEntity.id, entityFromUnit.id)
        assertEquals(unitEntity.unitNumber, entityFromUnit.unitNumber)
        assertEquals(unitEntity.residentName, entityFromUnit.residentName)
        assertEquals(unitEntity.areaSqm, entityFromUnit.areaSqm, 0.01)
    }

    @Test
    fun testManagerProfileSchema() {
        val manager = ManagerProfile(
            userId = "mgr-100",
            name = "مهندس علوی",
            phone = "09123456789",
            email = "manager@building.ir",
            buildingId = "bld-test-001",
            role = "MANAGER"
        )

        val map = manager.toMap()
        assertEquals("mgr-100", map["userId"])
        assertEquals("مهندس علوی", map["name"])
        assertEquals("MANAGER", map["role"])
        assertEquals("bld-test-001", map["buildingId"])
    }

    @Test
    fun testResidentProfileSchema() {
        val resident = ResidentProfile(
            userId = "res-200",
            name = "خانم کریمی",
            phone = "09351234567",
            unitId = "unit-302-id",
            unitNumber = 302,
            buildingId = "bld-test-001",
            role = "RESIDENT",
            qrAccessCode = "QR-ACCESS-KEY-2026"
        )

        val map = resident.toMap()
        assertEquals("res-200", map["userId"])
        assertEquals("خانم کریمی", map["name"])
        assertEquals("RESIDENT", map["role"])
        assertEquals(302, map["unitNumber"])
        assertEquals("QR-ACCESS-KEY-2026", map["qrAccessCode"])
    }

    @Test
    fun testManagerAndResidentRecords() {
        val mgrRecord = ManagerRecord(
            recordId = "rec-mgr-1",
            buildingId = "bld-test-001",
            type = "EXPENSE",
            title = "تعمیر موتورخانه",
            amount = 3500000L,
            createdBy = "mgr-100"
        )
        val mgrMap = mgrRecord.toMap()
        assertEquals(3500000L, mgrMap["amount"])
        assertEquals("EXPENSE", mgrMap["type"])

        val resRecord = ResidentRecord(
            recordId = "rec-res-1",
            userId = "res-200",
            unitId = "unit-302-id",
            buildingId = "bld-test-001",
            type = "TICKET",
            details = "خرابی روشنایی پاگرد طبقه سوم"
        )
        val resMap = resRecord.toMap()
        assertEquals("TICKET", resMap["type"])
        assertEquals("unit-302-id", resMap["unitId"])
    }

    @Test
    fun testHandleFirestoreErrorStructuredJson() {
        val testException = SecurityException("Missing or insufficient permissions.")
        val jsonOutput = handleFirestoreError(testException, OperationType.WRITE, "buildings/bld-001")

        assertNotNull(jsonOutput)
        val jsonObject = JSONObject(jsonOutput)
        assertEquals("write", jsonObject.getString("operationType"))
        assertEquals("buildings/bld-001", jsonObject.getString("path"))
        assertTrue(jsonObject.getString("error").contains("permissions"))
        assertTrue(jsonObject.has("authInfo"))
    }
}
