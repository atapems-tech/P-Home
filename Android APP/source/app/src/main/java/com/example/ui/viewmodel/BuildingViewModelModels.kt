package com.example.ui.viewmodel

enum class UserRole {
    MANAGER,
    RESIDENT,
    TECHNICIAN
}

enum class ManagerTab {
    DASHBOARD,
    FINANCE,
    UNITS,
    TICKETS,
    ANNOUNCEMENTS,
    BUILDING_MGMT
}

enum class ResidentTab {
    HOME,
    MY_PAYMENTS,
    NEW_PAYMENT,
    MY_TICKETS,
    ANNOUNCEMENTS
}

enum class TechnicianTab {
    OFFERS,
    ACTIVE_JOBS,
    PROMOTIONS,
    PROFILE
}

sealed class AuthUiState {
    object LoggedOut : AuthUiState()
    data class ForceChangePassword(
        val role: UserRole,
        val unitId: String,
        val unitNumber: Int = 0,
        val residentName: String = ""
    ) : AuthUiState()

    data class Authenticated(
        val role: UserRole,
        val unitId: String
    ) : AuthUiState()
}

data class FinancialSummary(
    val totalBalance: Long,
    val totalApprovedIncome: Long,
    val totalExpenses: Long,
    val totalOutstandingDebt: Long,
    val pendingPaymentsCount: Int
)

data class ManagerQrState(
    val payload: String = "",
    val generatedAt: Long = 0L,
    val expiresAt: Long = 0L,
    val buildingId: String = "",
    val buildingName: String = "",
    val relayToken: String = "",
    val inviteCode: String = "",
    val inviteLink: String = "",
    val webInviteLink: String = "",
    val validDays: Int = 1
)
