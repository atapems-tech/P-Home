package com.example.ui.viewmodel

import com.example.data.model.TechnicianEntity
import com.example.data.model.UnitEntity

/**
 * لایه کنترل دسترسی مبتنی بر نقش (RBAC) در ViewModel برای جلوگیری از فراخوانی غیرمجاز عملیات حساس.
 */
object RbacGuardHelper {

    fun requireManager(
        currentRole: UserRole,
        actionLabel: String,
        buildingId: String,
        onMessage: (String) -> Unit,
        onDenyAudit: (buildingId: String, details: String) -> Unit
    ): Boolean {
        if (currentRole == UserRole.MANAGER) return true
        val msg = "عدم دسترسی: فقط مدیر ساختمان مجاز به انجام «$actionLabel» است."
        onMessage(msg)
        onDenyAudit(buildingId, "نقش فعلی: ${currentRole.name} | عملیات مسدودشده: $actionLabel")
        return false
    }

    fun requireResidentUnitOwnerOrManager(
        currentRole: UserRole,
        sessionUnitId: String,
        targetUnit: UnitEntity?,
        actionLabel: String,
        buildingId: String,
        onMessage: (String) -> Unit,
        onDenyAudit: (buildingId: String, details: String) -> Unit
    ): Boolean {
        if (currentRole == UserRole.MANAGER) return true
        if (currentRole != UserRole.RESIDENT) {
            onMessage("عدم دسترسی: نقش فعلی مجاز به انجام «$actionLabel» نیست.")
            onDenyAudit(buildingId, "نقش فعلی: ${currentRole.name} | عملیات: $actionLabel")
            return false
        }
        val unit = targetUnit
        if (unit == null || sessionUnitId.isBlank() || unit.id != sessionUnitId) {
            onMessage("عدم دسترسی: فقط مالک یا ساکن همان واحد مجاز به «$actionLabel» است.")
            onDenyAudit(buildingId, "تطابق نامعتبر واحد ($sessionUnitId != ${unit?.id}) | عملیات: $actionLabel")
            return false
        }
        val status = unit.membershipStatus.uppercase()
        if (status == "PENDING" || status == "SUSPENDED") {
            onMessage("حساب واحد شما در انتظار تأیید مدیر یا معلق است؛ امکان «$actionLabel» پس از تأیید مدیر فعال می‌شود.")
            onDenyAudit(buildingId, "وضعیت واحد ${unit.unitNumber}: ${unit.membershipStatus} | عملیات: $actionLabel")
            return false
        }
        return true
    }

    fun requireResidentUnitOrManagerByNumber(
        currentRole: UserRole,
        sessionUnitId: String,
        units: List<UnitEntity>,
        targetUnitNumber: Int,
        actionLabel: String,
        buildingId: String,
        onMessage: (String) -> Unit,
        onDenyAudit: (buildingId: String, details: String) -> Unit
    ): Boolean {
        if (currentRole == UserRole.MANAGER) return true
        val matchedUnit = units.find { it.unitNumber == targetUnitNumber }
        return requireResidentUnitOwnerOrManager(
            currentRole = currentRole,
            sessionUnitId = sessionUnitId,
            targetUnit = matchedUnit,
            actionLabel = actionLabel,
            buildingId = buildingId,
            onMessage = onMessage,
            onDenyAudit = onDenyAudit
        )
    }

    fun requireVerifiedTechnicianOrManager(
        currentRole: UserRole,
        sessionTechId: String,
        targetTechId: String,
        technicians: List<TechnicianEntity>,
        actionLabel: String,
        buildingId: String,
        onMessage: (String) -> Unit,
        onDenyAudit: (buildingId: String, details: String) -> Unit
    ): Boolean {
        if (currentRole == UserRole.MANAGER) return true
        if (currentRole != UserRole.TECHNICIAN) {
            onMessage("عدم دسترسی: این عملیات مخصوص تعمیرکار مجاز است.")
            onDenyAudit(buildingId, "نقش فعلی: ${currentRole.name} | عملیات: $actionLabel")
            return false
        }
        if (sessionTechId.isNotBlank() && targetTechId != sessionTechId) {
            onMessage("عدم دسترسی: امکان تغییر وضعیت حساب تعمیرکار دیگر وجود ندارد.")
            onDenyAudit(buildingId, "تطابق نامعتبر تعمیرکار ($sessionTechId != $targetTechId) | عملیات: $actionLabel")
            return false
        }
        val tech = technicians.find { it.id == targetTechId }
        if (tech != null && !tech.isVerified) {
            onMessage("حساب تعمیرکار شما هنوز توسط مدیر تأیید صلاحیت نشده یا معلق است.")
            onDenyAudit(buildingId, "تعمیرکار تأییدنشده ($targetTechId) | عملیات: $actionLabel")
            return false
        }
        return true
    }
}
