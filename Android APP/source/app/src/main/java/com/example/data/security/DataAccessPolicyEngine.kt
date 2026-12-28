package com.example.data.security

import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderStatus
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.ServiceOfferEntity
import com.example.data.model.TechnicianEntity
import com.example.data.model.UnitEntity
import com.example.ui.viewmodel.UserRole
import com.example.util.PersianDateUtil

enum class AccessLockReason {
    NONE,
    REGISTRATION_FEE_REQUIRED,
    ACTIVE_ORDER_REQUIRED,
    RESTRICTED_OTHER_UNIT
}

data class AccessEvaluation(
    val isAllowed: Boolean,
    val reason: AccessLockReason,
    val badgeLabel: String = "",
    val actionLabel: String = "",
    val explanation: String = ""
) {
    companion object {
        val ALLOWED = AccessEvaluation(isAllowed = true, reason = AccessLockReason.NONE)
    }
}

/**
 * موتور مرکزی تصمیم‌گیری سیاست حاکمیت داده، ماسک‌سازی استاندارد فارسی و فیلترینگ PII
 */
object DataAccessPolicyEngine {

    const val PAYMENT_METHOD_REGISTRATION_FEE = "REGISTRATION_FEE"
    const val REGISTRATION_FEE_NOTE_TAG = "[هزینه ثبت‌نام اولیه]"

    private val ACTIVE_ORDER_STATUSES = setOf(
        RepairOrderStatus.APPROVED,
        RepairOrderStatus.DISPATCHED,
        RepairOrderStatus.IN_PROGRESS
    )

    private val COMPLETED_ORDER_STATUSES = setOf(
        RepairOrderStatus.COMPLETED,
        RepairOrderStatus.PAID
    )

    private val PUBLIC_EMERGENCY_NUMBERS = setOf(
        "110", "112", "115", "118", "121", "122", "125", "194", "197", "137", "141"
    )

    fun isRegistrationFeePayment(payment: PaymentReceiptEntity): Boolean {
        if (payment.paymentMethod.equals(PAYMENT_METHOD_REGISTRATION_FEE, ignoreCase = true)) return true
        return payment.note.contains(REGISTRATION_FEE_NOTE_TAG) ||
            payment.note.contains("ثبت‌نام اولیه") ||
            payment.note.contains("ثبت نام اولیه")
    }

    fun isRegistrationFeeApprovedForUnit(
        unitId: String,
        entitlements: Map<String, AccessEntitlement>,
        payments: List<PaymentReceiptEntity> = emptyList()
    ): Boolean {
        if (unitId.isBlank()) return false
        if (entitlements[unitId]?.registrationFeePaid == true) return true
        return payments.any { payment ->
            payment.unitId == unitId &&
                payment.status.equals("Approved", ignoreCase = true) &&
                isRegistrationFeePayment(payment)
        }
    }

    enum class RegistrationFeeStatus {
        APPROVED,
        PENDING_REVIEW,
        UNPAID
    }

    fun evaluateRegistrationFeeStatus(
        unitId: String,
        entitlements: Map<String, AccessEntitlement>,
        payments: List<PaymentReceiptEntity> = emptyList()
    ): RegistrationFeeStatus {
        if (isRegistrationFeeApprovedForUnit(unitId, entitlements, payments)) {
            return RegistrationFeeStatus.APPROVED
        }
        if (unitId.isNotBlank() && payments.any { payment ->
                payment.unitId == unitId &&
                    payment.status.contains("PENDING", ignoreCase = true) &&
                    isRegistrationFeePayment(payment)
            }
        ) {
            return RegistrationFeeStatus.PENDING_REVIEW
        }
        return RegistrationFeeStatus.UNPAID
    }

    fun isPublicEmergencyNumber(rawPhone: String): Boolean {
        val digits = PersianDateUtil.toLatinDigits(rawPhone).filter { it.isDigit() }
        return digits in PUBLIC_EMERGENCY_NUMBERS
    }

    fun matchesTechnicianAndOrder(tech: TechnicianEntity, order: RepairOrderEntity): Boolean {
        if (tech.id.isNotBlank() && order.technicianId.isNotBlank()) {
            return order.technicianId == tech.id
        }
        val cleanTechPhone = PersianDateUtil.toLatinDigits(tech.phoneNumber).filter { it.isDigit() }
        val cleanOrderPhone = PersianDateUtil.toLatinDigits(order.technicianPhone).filter { it.isDigit() }
        if (cleanTechPhone.length >= 8 && cleanOrderPhone == cleanTechPhone) return true
        return tech.fullName.isNotBlank() &&
            order.technicianName.trim().equals(tech.fullName.trim(), ignoreCase = true)
    }

    fun evaluateOrderContactGrantWindow(
        order: RepairOrderEntity,
        policy: DataGovernancePolicy,
        nowMs: Long = System.currentTimeMillis()
    ): Pair<Boolean, Long> {
        val status = order.status.trim().uppercase()
        return when {
            status in ACTIVE_ORDER_STATUSES -> true to 0L
            status in COMPLETED_ORDER_STATUSES -> {
                val graceHours = policy.postOrderContactGraceHours.coerceAtLeast(0)
                if (graceHours == 0) {
                    false to 0L
                } else {
                    val baseTime = if (order.updatedTimestamp > 0L) order.updatedTimestamp else order.createdTimestamp
                    val expiresAt = baseTime + (graceHours.toLong() * 3_600_000L)
                    (nowMs <= expiresAt) to expiresAt
                }
            }
            else -> false to 0L
        }
    }

    fun hasActiveGrantForTechnician(
        unitId: String,
        technician: TechnicianEntity,
        policy: DataGovernancePolicy,
        repairOrders: List<RepairOrderEntity>,
        contactGrants: Map<String, ContactGrant>,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (unitId.isBlank()) return false
        val grantMatch = contactGrants.values.any { grant ->
            grant.unitId == unitId &&
                grant.isValidAt(nowMs) &&
                (
                    (grant.technicianId.isNotBlank() && grant.technicianId == technician.id) ||
                        (technician.fullName.isNotBlank() && grant.technicianName.trim().equals(technician.fullName.trim(), ignoreCase = true)) ||
                        (normalizeDigits(technician.phoneNumber).length >= 8 &&
                            normalizeDigits(grant.technicianPhone) == normalizeDigits(technician.phoneNumber))
                    )
        }
        if (grantMatch) return true
        return repairOrders.any { order ->
            order.unitId == unitId &&
                matchesTechnicianAndOrder(technician, order) &&
                evaluateOrderContactGrantWindow(order, policy, nowMs).first
        }
    }

    fun evaluateTechnicianPhoneAccess(
        role: UserRole,
        currentUnitId: String,
        currentTechnicianId: String,
        technician: TechnicianEntity,
        policy: DataGovernancePolicy,
        entitlements: Map<String, AccessEntitlement>,
        repairOrders: List<RepairOrderEntity>,
        contactGrants: Map<String, ContactGrant>,
        payments: List<PaymentReceiptEntity> = emptyList(),
        nowMs: Long = System.currentTimeMillis()
    ): AccessEvaluation {
        if (role == UserRole.MANAGER) return AccessEvaluation.ALLOWED
        if (role == UserRole.TECHNICIAN && currentTechnicianId.isNotBlank() && currentTechnicianId == technician.id) {
            return AccessEvaluation.ALLOWED
        }
        if (role != UserRole.RESIDENT) {
            return AccessEvaluation(
                isAllowed = false,
                reason = AccessLockReason.ACTIVE_ORDER_REQUIRED,
                badgeLabel = "نیاز به سفارش فعال",
                actionLabel = "ثبت سفارش تعمیر",
                explanation = "شماره تماس مستقیم تکنسین فقط برای مدیر ساختمان و ساکن دارای سفارش تعمیر فعال قابل نمایش است."
            )
        }
        if (policy.requireRegistrationFeeForTechPhone &&
            !isRegistrationFeeApprovedForUnit(currentUnitId, entitlements, payments)
        ) {
            return registrationFeeLockedEvaluation(
                policy = policy,
                explanation = "برای مشاهده شماره تماس و فعال‌سازی دکمه تماس مستقیم تکنسین‌ها، ابتدا باید هزینه ثبت‌نام اولیه واحد (${PersianDateUtil.formatCurrencyToman(policy.registrationFeeAmount)}) پرداخت و تأیید شود و سپس سفارش تعمیر فعال با همان تکنسین ثبت گردد."
            )
        }
        if (policy.requireActiveOrderForTechPhone &&
            !hasActiveGrantForTechnician(currentUnitId, technician, policy, repairOrders, contactGrants, nowMs)
        ) {
            return activeOrderLockedEvaluation(
                explanation = "پرداخت ثبت‌نام اولیه شما تأیید شده است. برای جلوگیری از تماس خارج از سامانه، شماره تماس مستقیم این تکنسین پس از ثبت سفارش تعمیر و پذیرش توسط تکنسین به‌صورت خودکار بازگشایی می‌شود."
            )
        }
        return AccessEvaluation.ALLOWED
    }

    fun evaluateTechnicianPhoneAccessByKey(
        role: UserRole,
        currentUnitId: String,
        currentTechnicianId: String,
        technicianId: String,
        technicianName: String,
        technicianPhone: String,
        policy: DataGovernancePolicy,
        entitlements: Map<String, AccessEntitlement>,
        repairOrders: List<RepairOrderEntity>,
        contactGrants: Map<String, ContactGrant>,
        payments: List<PaymentReceiptEntity> = emptyList(),
        nowMs: Long = System.currentTimeMillis()
    ): AccessEvaluation {
        val virtualTech = TechnicianEntity(
            id = technicianId,
            buildingId = "",
            fullName = technicianName,
            phoneNumber = technicianPhone,
            specialtiesCsv = ""
        )
        return evaluateTechnicianPhoneAccess(
            role = role,
            currentUnitId = currentUnitId,
            currentTechnicianId = currentTechnicianId,
            technician = virtualTech,
            policy = policy,
            entitlements = entitlements,
            repairOrders = repairOrders,
            contactGrants = contactGrants,
            payments = payments,
            nowMs = nowMs
        )
    }

    fun evaluateOrderTechnicianPhoneAccess(
        role: UserRole,
        currentUnitId: String,
        order: RepairOrderEntity,
        policy: DataGovernancePolicy,
        entitlements: Map<String, AccessEntitlement>,
        contactGrants: Map<String, ContactGrant>,
        payments: List<PaymentReceiptEntity> = emptyList(),
        nowMs: Long = System.currentTimeMillis()
    ): AccessEvaluation {
        if (role == UserRole.MANAGER || role == UserRole.TECHNICIAN) return AccessEvaluation.ALLOWED
        if (policy.requireRegistrationFeeForTechPhone &&
            !isRegistrationFeeApprovedForUnit(currentUnitId, entitlements, payments)
        ) {
            return registrationFeeLockedEvaluation(
                policy = policy,
                explanation = "برای مشاهده شماره تماس تکنسین اعزامی در این سفارش، ابتدا هزینه ثبت‌نام اولیه واحد (${PersianDateUtil.formatCurrencyToman(policy.registrationFeeAmount)}) را پرداخت کنید."
            )
        }
        val orderValid = order.unitId == currentUnitId &&
            (evaluateOrderContactGrantWindow(order, policy, nowMs).first ||
                contactGrants[order.id]?.isValidAt(nowMs) == true)
        if (policy.requireActiveOrderForTechPhone && !orderValid) {
            return activeOrderLockedEvaluation(
                explanation = "شماره تماس تکنسین فقط زمانی که سفارش تعمیر در وضعیت فعال و پذیرفته‌شده باشد (یا در مهلت پیگیری گارانتی پس از اتمام) نمایش داده می‌شود."
            )
        }
        return AccessEvaluation.ALLOWED
    }

    fun evaluateServiceOfferAccess(
        role: UserRole,
        currentUnitId: String,
        currentTechnicianId: String,
        offer: ServiceOfferEntity,
        policy: DataGovernancePolicy,
        entitlements: Map<String, AccessEntitlement>,
        payments: List<PaymentReceiptEntity> = emptyList()
    ): AccessEvaluation {
        if (role == UserRole.MANAGER) return AccessEvaluation.ALLOWED
        if (role == UserRole.TECHNICIAN && currentTechnicianId.isNotBlank() && currentTechnicianId == offer.technicianId) {
            return AccessEvaluation.ALLOWED
        }
        if (role == UserRole.RESIDENT &&
            policy.requireRegistrationFeeForOffers &&
            !isRegistrationFeeApprovedForUnit(currentUnitId, entitlements, payments)
        ) {
            return registrationFeeLockedEvaluation(
                policy = policy,
                explanation = "برای مشاهده تعرفه نهایی تخفیف‌دار، کد تخفیف و رزرو پیشنهادهای ویژه تکنسین‌ها، ابتدا هزینه ثبت‌نام اولیه واحد (${PersianDateUtil.formatCurrencyToman(policy.registrationFeeAmount)}) را پرداخت و تأیید نمایید."
            )
        }
        return AccessEvaluation.ALLOWED
    }

    fun evaluateUnitPiiAccess(
        role: UserRole,
        currentUnitId: String,
        targetUnitId: String,
        policy: DataGovernancePolicy
    ): AccessEvaluation {
        if (role == UserRole.MANAGER) return AccessEvaluation.ALLOWED
        if (!policy.hideOtherUnitsPiiFromResidents) return AccessEvaluation.ALLOWED
        if (currentUnitId.isNotBlank() && currentUnitId == targetUnitId) return AccessEvaluation.ALLOWED
        return AccessEvaluation(
            isAllowed = false,
            reason = AccessLockReason.RESTRICTED_OTHER_UNIT,
            badgeLabel = "محرمانه (سایر واحدها)",
            actionLabel = "بستن",
            explanation = "مطابق سیاست حریم خصوصی ساختمان، اطلاعات تماس، کد ملی، پلاک و بدهی سایر واحدها فقط برای مدیر ساختمان و مالک همان واحد قابل مشاهده است."
        )
    }

    fun sanitizeUnitForRole(
        unit: UnitEntity,
        role: UserRole,
        currentUnitId: String,
        policy: DataGovernancePolicy
    ): UnitEntity {
        val allowed = evaluateUnitPiiAccess(role, currentUnitId, unit.id, policy).isAllowed
        if (allowed) return unit
        return unit.copy(
            residentName = "واحد ${PersianDateUtil.formatInt(unit.unitNumber)}",
            residentPhone = "",
            currentDebt = 0L,
            secretAccessKey = ""
        )
    }

    fun sanitizeResidentForRole(
        resident: ResidentInfoEntity,
        role: UserRole,
        currentUnitNumber: Int?,
        policy: DataGovernancePolicy
    ): ResidentInfoEntity {
        if (role == UserRole.MANAGER || !policy.hideOtherUnitsPiiFromResidents) return resident
        if (currentUnitNumber != null && resident.unitNumber == currentUnitNumber) return resident
        return resident.copy(
            fullName = "ساکن واحد ${PersianDateUtil.formatInt(resident.unitNumber)}",
            phoneNumber = "",
            nationalId = "",
            emergencyContact = "",
            vehiclePlate = ""
        )
    }

    fun maskPhoneNumberPersian(rawPhone: String): String {
        val digits = normalizeDigits(rawPhone)
        if (digits.isBlank()) return "••• ••• ••••"
        if (digits.length < 7) return "•••• ${PersianDateUtil.toPersianDigits(digits.takeLast(2))}"
        val prefix = digits.take(4)
        val suffix = digits.takeLast(2)
        return "${PersianDateUtil.toPersianDigits(prefix)} ••• •• ${PersianDateUtil.toPersianDigits(suffix)}"
    }

    fun maskPromoCode(rawCode: String): String =
        if (rawCode.isBlank()) "" else "••••••"

    fun maskPricePersian(): String = "•••,••• تومان"

    private fun registrationFeeLockedEvaluation(
        policy: DataGovernancePolicy,
        explanation: String
    ) = AccessEvaluation(
        isAllowed = false,
        reason = AccessLockReason.REGISTRATION_FEE_REQUIRED,
        badgeLabel = "قفل ثبت‌نام اولیه",
        actionLabel = "پرداخت و بازگشایی",
        explanation = explanation.ifBlank {
            "مبلغ هزینه ثبت‌نام اولیه: ${PersianDateUtil.formatCurrencyToman(policy.registrationFeeAmount)}"
        }
    )

    private fun activeOrderLockedEvaluation(explanation: String) = AccessEvaluation(
        isAllowed = false,
        reason = AccessLockReason.ACTIVE_ORDER_REQUIRED,
        badgeLabel = "نیاز به سفارش فعال",
        actionLabel = "ثبت سفارش تعمیر",
        explanation = explanation
    )

    private fun normalizeDigits(raw: String): String =
        PersianDateUtil.toLatinDigits(raw).filter { it.isDigit() }
}
