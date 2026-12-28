package com.example

import com.example.data.model.FirestoreBuildingUnit
import com.example.data.model.ManagerProfile
import com.example.data.model.ResidentProfile
import com.example.data.model.UnitEntity
import com.example.ui.viewmodel.AuthUiState
import com.example.ui.viewmodel.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationAndFirestoreModelTest {

    @Test
    fun testAuthUiStateTransitionsModel() {
        val loggedOut: AuthUiState = AuthUiState.LoggedOut
        assertTrue(loggedOut is AuthUiState.LoggedOut)

        val forceChange = AuthUiState.ForceChangePassword(
            role = UserRole.RESIDENT,
            unitId = "unit-101",
            unitNumber = 101,
            residentName = "علی رضایی"
        )
        assertEquals(UserRole.RESIDENT, forceChange.role)
        assertEquals(101, forceChange.unitNumber)

        val authenticated = AuthUiState.Authenticated(
            role = UserRole.MANAGER,
            unitId = ""
        )
        assertEquals(UserRole.MANAGER, authenticated.role)
    }

    @Test
    fun testFirestoreBuildingUnitSerializationAndMapping() {
        val originalUnit = UnitEntity(
            id = "unit-101-uuid",
            buildingId = "bld-nilufar-001",
            unitNumber = 101,
            residentName = "علی رضایی",
            residentPhone = "09121112233",
            areaSqm = 95.5,
            personCount = 3,
            membershipStatus = "Active",
            floorNumber = 1,
            currentDebt = 850000L
        )

        val firestoreUnit = FirestoreBuildingUnit.fromUnitEntity(originalUnit, creatorId = "Manager")
        assertEquals("unit-101-uuid", firestoreUnit.id)
        assertEquals("bld-nilufar-001", firestoreUnit.buildingId)
        assertEquals(101, firestoreUnit.unitNumber)
        assertEquals("علی رضایی", firestoreUnit.residentName)
        assertEquals(95.5, firestoreUnit.areaSqm, 0.01)

        val map = firestoreUnit.toMap()
        assertEquals(101, map["unitNumber"])
        assertEquals("علی رضایی", map["residentName"])
        assertEquals("Manager", map["createdBy"])

        val backToRoom = firestoreUnit.toUnitEntity()
        assertEquals(originalUnit.id, backToRoom.id)
        assertEquals(originalUnit.unitNumber, backToRoom.unitNumber)
        assertEquals(originalUnit.residentName, backToRoom.residentName)
        assertEquals(originalUnit.currentDebt, backToRoom.currentDebt)
    }

    @Test
    fun testSeparateManagerAndResidentProfiles() {
        val manager = ManagerProfile(
            userId = "mgr-user-001",
            name = "مهندس احمدی",
            phone = "09120000000",
            email = "manager@example.com",
            buildingId = "bld-nilufar-001",
            role = "MANAGER"
        )
        assertEquals("MANAGER", manager.role)
        assertEquals("mgr-user-001", manager.toMap()["userId"])

        val resident = ResidentProfile(
            userId = "res-user-002",
            name = "سهراب سپهری",
            phone = "09123334455",
            unitId = "unit-101-uuid",
            unitNumber = 101,
            buildingId = "bld-nilufar-001",
            role = "RESIDENT"
        )
        assertEquals("RESIDENT", resident.role)
        assertEquals(101, resident.toMap()["unitNumber"])
        assertEquals("res-user-002", resident.toMap()["userId"])
    }
}
