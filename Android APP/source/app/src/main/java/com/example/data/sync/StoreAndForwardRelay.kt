package com.example.data.sync

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class QrInvitationData(
    val buildingId: String,
    val buildingName: String,
    val securityToken: String,
    val generatedAt: Long = 0L,
    val expiresAt: Long = 0L,
    val isValid: Boolean,
    val isExpired: Boolean = false,
    val errorMessage: String? = null,
    val inviteCode: String = "",
    val inviteLink: String = "",
    val webInviteLink: String = "",
    val rawPayload: String = ""
) {
    fun remainingMillis(now: Long = System.currentTimeMillis()): Long = (expiresAt - now).coerceAtLeast(0L)

    fun remainingTimeFormatted(now: Long = System.currentTimeMillis()): String {
        if (expiresAt <= now) return "منقضی شده (مهلت اعتبار به پایان رسیده)"
        val diff = expiresAt - now
        val days = diff / StoreAndForwardRelay.ONE_DAY_MILLIS
        val hours = (diff / (1000 * 60 * 60)) % 24
        val minutes = (diff / (1000 * 60)) % 60
        return if (days >= 1) "$days روز و $hours ساعت باقی‌مانده"
        else "${diff / (1000 * 60 * 60)} ساعت و $minutes دقیقه باقی‌مانده"
    }
}

class StoreAndForwardRelay {

    companion object {
        const val ONE_DAY_MILLIS = 24L * 60L * 60L * 1000L
        const val INVITE_APP_SCHEME = "parmishome"
        const val INVITE_APP_HOST = "invite"
        const val INVITE_WEB_BASE_URL = "https://ais-pre-qosoprsxkv4l3czfx2axc4-475666415678.us-east1.run.app/invite"
        const val INVITE_DEV_WEB_BASE_URL = "https://ais-dev-qosoprsxkv4l3czfx2axc4-475666415678.us-east1.run.app/invite"
    }

    private val _isManagerOnline = MutableStateFlow(true)
    val isManagerOnline: StateFlow<Boolean> = _isManagerOnline.asStateFlow()

    private val _lastSyncTimestamp = MutableStateFlow(System.currentTimeMillis())
    val lastSyncTimestamp: StateFlow<Long> = _lastSyncTimestamp.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    fun setManagerOnline(online: Boolean) {
        _isManagerOnline.value = online
        if (online) _lastSyncTimestamp.value = System.currentTimeMillis()
    }

    fun triggerManualSync() {
        if (_isManagerOnline.value) _lastSyncTimestamp.value = System.currentTimeMillis()
    }

    fun generateUniqueInviteToken(buildingId: String): String =
        InviteQrSecurityCodec.generateUniqueInviteToken(buildingId)

    fun buildInviteCode(buildingId: String, token: String): String =
        InviteQrSecurityCodec.buildInviteCode(buildingId, token)

    fun buildInviteDeepLink(
        buildingId: String,
        buildingName: String,
        token: String,
        generatedAt: Long,
        expiresAt: Long
    ): String = InviteQrSecurityCodec.buildInviteDeepLink(buildingId, buildingName, token, generatedAt, expiresAt)

    fun buildShareableInviteUrl(
        buildingId: String,
        buildingName: String,
        token: String,
        generatedAt: Long,
        expiresAt: Long
    ): String = InviteQrSecurityCodec.buildShareableInviteUrl(buildingId, buildingName, token, generatedAt, expiresAt)

    fun generateInvitationQr(
        buildingId: String,
        buildingName: String,
        token: String,
        validDurationMillis: Long = ONE_DAY_MILLIS
    ): String = InviteQrSecurityCodec.generateInvitationQr(buildingId, buildingName, token, validDurationMillis)

    fun generateInvitationQr(
        buildingId: String,
        buildingName: String,
        token: String,
        validDays: Int
    ): String = generateInvitationQr(buildingId, buildingName, token, validDays.coerceAtLeast(1) * ONE_DAY_MILLIS)

    fun parseInvitationQr(
        qrContent: String,
        activeInviteHintPayload: String? = null
    ): QrInvitationData = InviteQrSecurityCodec.parseInvitationQr(qrContent, activeInviteHintPayload)

    fun generateVisitorPassQr(
        buildingId: String,
        passCode: String,
        unitNumber: Int,
        visitorName: String,
        purpose: String = "GUEST",
        validUntilTimestamp: Long = System.currentTimeMillis() + (12 * 60 * 60 * 1000L)
    ): String = "VISITOR_PASS|$buildingId|$passCode|$unitNumber|$visitorName|$purpose|$validUntilTimestamp"

    fun parseVisitorPassQr(qrContent: String): VisitorPassQrData {
        val parts = qrContent.trim().split("|")
        if (parts.size < 7 || parts[0] != "VISITOR_PASS") {
            return VisitorPassQrData("", "", 0, "", "", 0L, isValid = false, errorMessage = "کد دسترسی تردد مراجع نامعتبر است.")
        }
        val buildingId = parts[1]
        val passCode = parts[2]
        val unitNumber = parts[3].toIntOrNull() ?: 0
        val visitorName = parts[4]
        val purpose = parts[5]
        val validUntil = parts[6].toLongOrNull() ?: 0L
        val isExpired = System.currentTimeMillis() > validUntil
        return VisitorPassQrData(
            buildingId = buildingId,
            passCode = passCode,
            unitNumber = unitNumber,
            visitorName = visitorName,
            purpose = purpose,
            validUntil = validUntil,
            isValid = !isExpired && passCode.isNotBlank(),
            isExpired = isExpired,
            errorMessage = if (isExpired) "کد دسترسی تردد مراجع منقضی شده است." else null
        )
    }

    fun generateResidentAccessQr(
        buildingId: String,
        unitNumber: Int,
        userId: String,
        residentName: String,
        accessSecret: String = UUID.randomUUID().toString().take(10),
        generatedAt: Long = System.currentTimeMillis()
    ): String = "RESIDENT_ACCESS|$buildingId|$unitNumber|$userId|$residentName|$accessSecret|$generatedAt"

    fun parseResidentAccessQr(qrContent: String): ResidentAccessQrData {
        val parts = qrContent.trim().split("|")
        if (parts.size < 7 || parts[0] != "RESIDENT_ACCESS") {
            return ResidentAccessQrData("", 0, "", "", "", 0L, isValid = false, errorMessage = "فرمت کد شناسایی دسترسی ساکن نامعتبر است.")
        }
        val buildingId = parts[1]
        val unitNumber = parts[2].toIntOrNull() ?: 0
        val userId = parts[3]
        val residentName = parts[4]
        val accessSecret = parts[5]
        val generatedAt = parts[6].toLongOrNull() ?: 0L
        return ResidentAccessQrData(
            buildingId = buildingId,
            unitNumber = unitNumber,
            userId = userId,
            residentName = residentName,
            accessSecret = accessSecret,
            generatedAt = generatedAt,
            isValid = buildingId.isNotBlank() && unitNumber > 0 && userId.isNotBlank(),
            errorMessage = null
        )
    }

    fun formatPersianTimestamp(timestamp: Long): String {
        val sdf = SimpleDateFormat("HH:mm - yyyy/MM/dd", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }
}

data class ResidentAccessQrData(
    val buildingId: String,
    val unitNumber: Int,
    val userId: String,
    val residentName: String,
    val accessSecret: String,
    val generatedAt: Long,
    val isValid: Boolean,
    val errorMessage: String? = null
)

data class VisitorPassQrData(
    val buildingId: String,
    val passCode: String,
    val unitNumber: Int,
    val visitorName: String,
    val purpose: String,
    val validUntil: Long,
    val isValid: Boolean,
    val isExpired: Boolean = false,
    val errorMessage: String? = null
) {
    fun remainingTimeFormatted(now: Long = System.currentTimeMillis()): String {
        if (validUntil <= now) return "منقضی شده"
        val diff = validUntil - now
        val hours = diff / (1000 * 60 * 60)
        val minutes = (diff / (1000 * 60)) % 60
        return "$hours ساعت و $minutes دقیقه باقی‌مانده"
    }
}
