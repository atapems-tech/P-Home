package com.example.ui.components

import androidx.compose.runtime.compositionLocalOf
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.ServiceOfferEntity
import com.example.data.model.TechnicianEntity
import com.example.data.security.AccessEntitlement
import com.example.data.security.AccessEvaluation
import com.example.data.security.ContactGrant
import com.example.data.security.DataAccessPolicyEngine
import com.example.data.security.DataGovernancePolicy
import com.example.ui.viewmodel.UserRole

data class DataGovernanceUiState(
    val role: UserRole = UserRole.MANAGER,
    val currentUnitId: String = "",
    val currentUnitNumber: Int? = null,
    val currentTechnicianId: String = "",
    val policy: DataGovernancePolicy = DataGovernancePolicy(
        requireRegistrationFeeForOffers = false,
        requireRegistrationFeeForTechPhone = false,
        requireActiveOrderForTechPhone = false,
        hideOtherUnitsPiiFromResidents = false
    ),
    val entitlements: Map<String, AccessEntitlement> = emptyMap(),
    val contactGrants: Map<String, ContactGrant> = emptyMap(),
    val repairOrders: List<RepairOrderEntity> = emptyList(),
    val payments: List<PaymentReceiptEntity> = emptyList(),
    val onRequestUnlock: (evaluation: AccessEvaluation, subjectTitle: String) -> Unit = { _, _ -> },
    val onPayRegistrationFee: () -> Unit = {},
    val onAuditManagerPhoneAccess: (subject: String) -> Unit = {},
    val orderMessageCounts: Map<String, Int> = emptyMap(),
    val orderUnreadCounts: Map<String, Int> = emptyMap(),
    val orderLastSenderRoles: Map<String, String> = emptyMap(),
    val onOpenOrderChat: (RepairOrderEntity) -> Unit = {}
) {
    fun unreadCountForOrder(orderId: String): Int = orderUnreadCounts[orderId] ?: 0

    fun isOrderAwaitingReply(orderId: String): Boolean {
        val lastSender = orderLastSenderRoles[orderId] ?: return false
        return lastSender.isNotBlank() && !lastSender.equals(role.name, ignoreCase = true)
    }

    fun isRegistrationFeePaid(): Boolean =
        role == UserRole.MANAGER ||
            DataAccessPolicyEngine.isRegistrationFeeApprovedForUnit(currentUnitId, entitlements, payments)

    fun registrationFeeStatus(): DataAccessPolicyEngine.RegistrationFeeStatus =
        if (role == UserRole.MANAGER) {
            DataAccessPolicyEngine.RegistrationFeeStatus.APPROVED
        } else {
            DataAccessPolicyEngine.evaluateRegistrationFeeStatus(currentUnitId, entitlements, payments)
        }

    fun evaluateTechPhone(
        technician: TechnicianEntity,
        overrideRole: UserRole = role
    ): AccessEvaluation = DataAccessPolicyEngine.evaluateTechnicianPhoneAccess(
        role = overrideRole,
        currentUnitId = currentUnitId,
        currentTechnicianId = currentTechnicianId,
        technician = technician,
        policy = policy,
        entitlements = entitlements,
        repairOrders = repairOrders,
        contactGrants = contactGrants,
        payments = payments
    )

    fun evaluateTechPhoneByKey(
        technicianId: String,
        technicianName: String,
        technicianPhone: String,
        overrideRole: UserRole = role
    ): AccessEvaluation = DataAccessPolicyEngine.evaluateTechnicianPhoneAccessByKey(
        role = overrideRole,
        currentUnitId = currentUnitId,
        currentTechnicianId = currentTechnicianId,
        technicianId = technicianId,
        technicianName = technicianName,
        technicianPhone = technicianPhone,
        policy = policy,
        entitlements = entitlements,
        repairOrders = repairOrders,
        contactGrants = contactGrants,
        payments = payments
    )

    fun evaluateOrderTechPhone(
        order: RepairOrderEntity,
        overrideRole: UserRole = role
    ): AccessEvaluation = DataAccessPolicyEngine.evaluateOrderTechnicianPhoneAccess(
        role = overrideRole,
        currentUnitId = currentUnitId,
        order = order,
        policy = policy,
        entitlements = entitlements,
        contactGrants = contactGrants,
        payments = payments
    )

    fun evaluateOffer(
        offer: ServiceOfferEntity,
        overrideRole: UserRole = role
    ): AccessEvaluation = DataAccessPolicyEngine.evaluateServiceOfferAccess(
        role = overrideRole,
        currentUnitId = currentUnitId,
        currentTechnicianId = currentTechnicianId,
        offer = offer,
        policy = policy,
        entitlements = entitlements,
        payments = payments
    )

    fun evaluateUnitPii(
        targetUnitId: String,
        overrideRole: UserRole = role
    ): AccessEvaluation = DataAccessPolicyEngine.evaluateUnitPiiAccess(
        role = overrideRole,
        currentUnitId = currentUnitId,
        targetUnitId = targetUnitId,
        policy = policy
    )
}

val LocalDataGovernanceContext = compositionLocalOf { DataGovernanceUiState() }
