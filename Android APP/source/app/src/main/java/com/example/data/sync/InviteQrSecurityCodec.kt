package com.example.data.sync

import com.example.data.security.CryptoAndKeystoreHelper
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale
import java.util.UUID

/**
 * کدک امن تولید و اعتبارسنجی لینک‌ها و کدهای QR دعوت ساختمان با امضای HMAC-SHA256.
 */
object InviteQrSecurityCodec {

    fun generateUniqueInviteToken(buildingId: String): String {
        val tag = sanitizeBuildingTag(buildingId)
        val suffix = UUID.randomUUID().toString().replace("-", "").take(12).uppercase(Locale.US)
        return "PM-$tag-$suffix"
    }

    fun buildInviteCode(buildingId: String, token: String): String {
        val tag = sanitizeBuildingTag(buildingId)
        val cleanToken = token
            .uppercase(Locale.US)
            .replace(Regex("[^A-Z0-9]"), "")
        val suffix = when {
            cleanToken.length >= 6 -> cleanToken.takeLast(6)
            cleanToken.isNotBlank() -> cleanToken
            else -> "INVITE"
        }
        return "PARMIS-$tag-$suffix"
    }

    fun buildInviteDeepLink(
        buildingId: String,
        buildingName: String,
        token: String,
        generatedAt: Long,
        expiresAt: Long
    ): String {
        val query = buildInviteQueryString(buildingId, buildingName, token, generatedAt, expiresAt)
        return "${StoreAndForwardRelay.INVITE_APP_SCHEME}://${StoreAndForwardRelay.INVITE_APP_HOST}?$query"
    }

    fun buildShareableInviteUrl(
        buildingId: String,
        buildingName: String,
        token: String,
        generatedAt: Long,
        expiresAt: Long
    ): String {
        val query = buildInviteQueryString(buildingId, buildingName, token, generatedAt, expiresAt)
        return "${StoreAndForwardRelay.INVITE_WEB_BASE_URL}?$query"
    }

    fun generateInvitationQr(
        buildingId: String,
        buildingName: String,
        token: String,
        validDurationMillis: Long = StoreAndForwardRelay.ONE_DAY_MILLIS
    ): String {
        val generatedAt = System.currentTimeMillis()
        val expiresAt = generatedAt + validDurationMillis
        val sig = CryptoAndKeystoreHelper.computeInviteSignature(
            buildingId = buildingId,
            buildingName = buildingName,
            relayToken = token,
            generatedAt = generatedAt,
            expiresAt = expiresAt
        )
        return "BUILDING_INVITE|$buildingId|$buildingName|$token|$generatedAt|$expiresAt|$sig"
    }

    fun parseInvitationQr(
        qrContent: String,
        activeInviteHintPayload: String? = null
    ): QrInvitationData {
        val trimmed = qrContent.trim()
        if (trimmed.isBlank()) {
            return invalidInvite("کد یا لینک دعوت خالی است.")
        }

        if (trimmed.startsWith("BUILDING_INVITE|")) {
            val parts = trimmed.split("|")
            if (parts.size < 5) {
                return invalidInvite("کد QR نامعتبر است یا مربوط به سامانه مدیریت ساختمان نمی‌باشد.")
            }
            val buildingId = parts[1].trim()
            val buildingName = parts[2].trim()
            val token = parts[3].trim()
            val generatedAt = if (parts.size >= 6) parts[4].toLongOrNull() ?: 0L else 0L
            val expiresAt = if (parts.size >= 6) parts[5].toLongOrNull() ?: 0L else parts[4].toLongOrNull() ?: 0L
            val signature = if (parts.size >= 7) parts[6].trim() else ""
            return buildValidatedInvitation(
                buildingId = buildingId,
                buildingName = buildingName,
                token = token,
                generatedAt = generatedAt,
                expiresAt = expiresAt,
                providedSignature = signature,
                rawPayload = trimmed
            )
        }

        if (isInviteUriFormat(trimmed)) {
            return parseInviteUri(trimmed)
        }

        if (!activeInviteHintPayload.isNullOrBlank() && activeInviteHintPayload.trim().startsWith("BUILDING_INVITE|")) {
            val hintData = parseInvitationQr(activeInviteHintPayload, activeInviteHintPayload = null)
            val normalizedInput = trimmed.uppercase(Locale.US)
            if (
                normalizedInput == hintData.inviteCode.uppercase(Locale.US) ||
                normalizedInput == hintData.securityToken.uppercase(Locale.US)
            ) {
                return hintData
            }
        }

        if (trimmed.uppercase(Locale.US).startsWith("PARMIS-")) {
            return invalidInvite("کد دعوت «$trimmed» در این ساختمان فعال نیست یا منقضی شده است. لطفاً لینک دعوت کامل یا کد QR را وارد کنید.")
        }

        return invalidInvite("کد QR نامعتبر است یا مربوط به سامانه مدیریت ساختمان نمی‌باشد.")
    }

    private fun buildValidatedInvitation(
        buildingId: String,
        buildingName: String,
        token: String,
        generatedAt: Long,
        expiresAt: Long,
        providedSignature: String,
        rawPayload: String
    ): QrInvitationData {
        val inviteCode = if (buildingId.isNotBlank()) buildInviteCode(buildingId, token) else ""
        val inviteLink = if (buildingId.isNotBlank()) {
            buildInviteDeepLink(buildingId, buildingName, token, generatedAt, expiresAt)
        } else ""
        val webInviteLink = if (buildingId.isNotBlank()) {
            buildShareableInviteUrl(buildingId, buildingName, token, generatedAt, expiresAt)
        } else ""

        val now = System.currentTimeMillis()
        if (expiresAt <= 0L || now > expiresAt) {
            return QrInvitationData(
                buildingId = buildingId,
                buildingName = buildingName,
                securityToken = token,
                generatedAt = generatedAt,
                expiresAt = expiresAt,
                isValid = false,
                isExpired = true,
                errorMessage = "مهلت اعتبار این کد یا لینک دعوت منقضی شده و به پایان رسیده است. لطفاً از مدیر ساختمان درخواست بازتولید کد جدید فرمایید.",
                inviteCode = inviteCode,
                inviteLink = inviteLink,
                webInviteLink = webInviteLink,
                rawPayload = rawPayload
            )
        }

        if (buildingId.isBlank()) {
            return QrInvitationData(
                buildingId = "",
                buildingName = buildingName,
                securityToken = token,
                generatedAt = generatedAt,
                expiresAt = expiresAt,
                isValid = false,
                errorMessage = "شناسه یکتای ساختمان در کد دعوت خالی است.",
                inviteCode = "",
                inviteLink = "",
                webInviteLink = "",
                rawPayload = rawPayload
            )
        }

        val isSigValid = CryptoAndKeystoreHelper.verifyInviteSignature(
            buildingId = buildingId,
            buildingName = buildingName,
            relayToken = token,
            generatedAt = generatedAt,
            expiresAt = expiresAt,
            providedSignature = providedSignature
        )
        if (!isSigValid) {
            return QrInvitationData(
                buildingId = buildingId,
                buildingName = buildingName,
                securityToken = token,
                generatedAt = generatedAt,
                expiresAt = expiresAt,
                isValid = false,
                isExpired = false,
                errorMessage = "امضای امنیتی کد یا لینک دعوت نامعتبر یا دستکاری‌شده است.",
                inviteCode = inviteCode,
                inviteLink = inviteLink,
                webInviteLink = webInviteLink,
                rawPayload = rawPayload
            )
        }

        return QrInvitationData(
            buildingId = buildingId,
            buildingName = buildingName,
            securityToken = token,
            generatedAt = generatedAt,
            expiresAt = expiresAt,
            isValid = true,
            isExpired = false,
            errorMessage = null,
            inviteCode = inviteCode,
            inviteLink = inviteLink,
            webInviteLink = webInviteLink,
            rawPayload = rawPayload
        )
    }

    private fun isInviteUriFormat(text: String): Boolean {
        val lower = text.lowercase(Locale.US)
        return lower.startsWith("${StoreAndForwardRelay.INVITE_APP_SCHEME}://") ||
            ((lower.startsWith("https://") || lower.startsWith("http://")) && lower.contains("/invite"))
    }

    private fun parseInviteUri(uriString: String): QrInvitationData {
        return try {
            val uri = URI(uriString)
            val params = parseQueryParams(uri.rawQuery.orEmpty())
            val buildingId = params["b"].orEmpty().trim()
            val buildingName = params["n"].orEmpty().trim().ifBlank { "مجتمع مسکونی" }
            val token = params["t"].orEmpty().trim()
            val generatedAt = params["g"]?.toLongOrNull() ?: 0L
            val expiresAt = params["e"]?.toLongOrNull() ?: 0L
            val signature = params["s"].orEmpty().trim()
            if (buildingId.isBlank() || expiresAt <= 0L) {
                invalidInvite("لینک دعوت ناقص یا نامعتبر است.")
            } else {
                val reconstructedPayload =
                    "BUILDING_INVITE|$buildingId|$buildingName|$token|$generatedAt|$expiresAt|$signature"
                buildValidatedInvitation(
                    buildingId = buildingId,
                    buildingName = buildingName,
                    token = token,
                    generatedAt = generatedAt,
                    expiresAt = expiresAt,
                    providedSignature = signature,
                    rawPayload = reconstructedPayload
                )
            }
        } catch (_: Exception) {
            invalidInvite("فرمت لینک دعوت نامعتبر است.")
        }
    }

    private fun buildInviteQueryString(
        buildingId: String,
        buildingName: String,
        token: String,
        generatedAt: Long,
        expiresAt: Long
    ): String {
        val code = buildInviteCode(buildingId, token)
        val sig = CryptoAndKeystoreHelper.computeInviteSignature(
            buildingId = buildingId,
            buildingName = buildingName,
            relayToken = token,
            generatedAt = generatedAt,
            expiresAt = expiresAt
        )
        return buildString {
            append("b=").append(urlEncode(buildingId))
            append("&n=").append(urlEncode(buildingName))
            append("&t=").append(urlEncode(token))
            append("&g=").append(generatedAt)
            append("&e=").append(expiresAt)
            append("&c=").append(urlEncode(code))
            append("&s=").append(urlEncode(sig))
        }
    }

    private fun sanitizeBuildingTag(buildingId: String): String {
        val cleaned = buildingId
            .removePrefix("bld-")
            .uppercase(Locale.US)
            .replace(Regex("[^A-Z0-9]"), "")
        return cleaned.take(4).ifBlank { "BLD" }
    }

    private fun parseQueryParams(rawQuery: String): Map<String, String> {
        if (rawQuery.isBlank()) return emptyMap()
        val result = mutableMapOf<String, String>()
        rawQuery.split("&").forEach { pair ->
            val idx = pair.indexOf('=')
            if (idx > 0) {
                val key = URLDecoder.decode(pair.substring(0, idx), "UTF-8")
                val value = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                result[key] = value
            }
        }
        return result
    }

    private fun urlEncode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun invalidInvite(message: String): QrInvitationData = QrInvitationData(
        buildingId = "",
        buildingName = "",
        securityToken = "",
        isValid = false,
        errorMessage = message
    )
}
