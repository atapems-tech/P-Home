package com.example.ui.viewmodel

import com.example.data.model.BuildingConfigEntity
import com.example.data.model.BuildingEntity
import com.example.data.model.ResidentProfile
import com.example.data.model.UnitEntity
import com.example.data.repository.BuildingRepository
import com.example.data.sync.QrInvitationData
import com.example.data.sync.StoreAndForwardRelay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Coordinates manager invite QR/link/code generation, personal resident access QRs,
 * and resident invite activation for specific building instances.
 */
class QrInviteAuthCoordinator(
    private val repository: BuildingRepository,
    private val scope: CoroutineScope,
    private val onMessage: (String) -> Unit
) {
    fun restoreQrFromConfig(config: BuildingConfigEntity?): ManagerQrState? {
        val now = System.currentTimeMillis()
        val payload = config?.activeQrPayload?.takeIf { it.isNotBlank() } ?: return null
        if (config.qrExpiresAt <= now) return null
        val bldId = config.resolvedBuildingId()
        if (bldId.isBlank() || config.buildingName.isBlank()) return null
        val parsed = repository.relay.parseInvitationQr(payload)
        val resolvedToken = parsed.securityToken.ifBlank { config.qrRelayToken }
        val resolvedGen = if (parsed.generatedAt > 0L) parsed.generatedAt else config.qrGeneratedAt
        val resolvedExp = if (parsed.expiresAt > 0L) parsed.expiresAt else config.qrExpiresAt
        val resolvedName = parsed.buildingName.ifBlank { config.buildingName }
        val validDays = ((resolvedExp - resolvedGen).coerceAtLeast(StoreAndForwardRelay.ONE_DAY_MILLIS) /
            StoreAndForwardRelay.ONE_DAY_MILLIS).toInt().coerceIn(1, 30)
        return ManagerQrState(
            payload = payload,
            generatedAt = resolvedGen,
            expiresAt = resolvedExp,
            buildingId = bldId,
            buildingName = resolvedName,
            relayToken = resolvedToken,
            inviteCode = parsed.inviteCode.ifBlank { repository.relay.buildInviteCode(bldId, resolvedToken) },
            inviteLink = parsed.inviteLink.ifBlank {
                repository.relay.buildInviteDeepLink(bldId, resolvedName, resolvedToken, resolvedGen, resolvedExp)
            },
            webInviteLink = parsed.webInviteLink.ifBlank {
                repository.relay.buildShareableInviteUrl(bldId, resolvedName, resolvedToken, resolvedGen, resolvedExp)
            },
            validDays = validDays
        )
    }

    fun getOrGenerateManagerQr(
        building: BuildingEntity?,
        current: ManagerQrState?,
        forceRegenerate: Boolean,
        validDays: Int = current?.validDays ?: 1,
        onStateUpdated: (ManagerQrState) -> Unit
    ): ManagerQrState {
        val bldId = building?.id?.takeIf { it.isNotBlank() } ?: "bld-${UUID.randomUUID().toString().take(8)}"
        val bldName = building?.name?.takeIf { it.isNotBlank() } ?: "ساختمان جدید"
        val resolvedDays = validDays.coerceIn(1, 30)
        val now = System.currentTimeMillis()

        if (
            !forceRegenerate &&
            current != null &&
            current.buildingId == bldId &&
            current.expiresAt > now &&
            current.validDays == resolvedDays &&
            current.inviteCode.isNotBlank() &&
            current.webInviteLink.isNotBlank()
        ) {
            return current
        }

        val token = if (forceRegenerate || current == null || current.relayToken.isBlank()) {
            repository.relay.generateUniqueInviteToken(bldId)
        } else {
            current.relayToken
        }

        val durationMillis = resolvedDays * StoreAndForwardRelay.ONE_DAY_MILLIS
        val payload = repository.relay.generateInvitationQr(
            buildingId = bldId,
            buildingName = bldName,
            token = token,
            validDurationMillis = durationMillis
        )
        val parsed = repository.relay.parseInvitationQr(payload)
        val generatedAt = parsed.generatedAt.takeIf { it > 0L } ?: now
        val expiresAt = parsed.expiresAt.takeIf { it > 0L } ?: (generatedAt + durationMillis)
        val inviteCode = parsed.inviteCode.ifBlank { repository.relay.buildInviteCode(bldId, token) }
        val inviteLink = parsed.inviteLink.ifBlank {
            repository.relay.buildInviteDeepLink(bldId, bldName, token, generatedAt, expiresAt)
        }
        val webInviteLink = parsed.webInviteLink.ifBlank {
            repository.relay.buildShareableInviteUrl(bldId, bldName, token, generatedAt, expiresAt)
        }

        val newState = ManagerQrState(
            payload = payload,
            generatedAt = generatedAt,
            expiresAt = expiresAt,
            buildingId = bldId,
            buildingName = bldName,
            relayToken = token,
            inviteCode = inviteCode,
            inviteLink = inviteLink,
            webInviteLink = webInviteLink,
            validDays = resolvedDays
        )
        onStateUpdated(newState)

        scope.launch {
            repository.updateActiveQrCode(
                payload = payload,
                generatedAt = generatedAt,
                expiresAt = expiresAt,
                relayToken = token
            )
            if (forceRegenerate) {
                repository.recordAuditLog(
                    buildingId = bldId,
                    actionType = "QR_REGENERATED",
                    description = "لینک و کد دعوت جدید ($inviteCode) برای ساختمان «$bldName» با مهلت $resolvedDays روز صادر شد.",
                    performedBy = "مدیر ساختمان",
                    details = "انقضا: ${repository.relay.formatPersianTimestamp(expiresAt)}"
                )
                onMessage("لینک و کد QR جدید ($inviteCode) با اعتبار $resolvedDays روزه صادر شد.")
            }
        }
        return newState
    }

    fun getOrGenerateResidentQr(
        building: BuildingEntity?,
        unit: UnitEntity
    ): String {
        val bldId = building?.id.orEmpty()
        val authenticatedUid = repository.firebaseAuthManager.currentUser?.uid
        val qrUserId = authenticatedUid ?: unit.id
        val qrPayload = repository.relay.generateResidentAccessQr(
            buildingId = bldId,
            unitNumber = unit.unitNumber,
            userId = qrUserId,
            residentName = unit.residentName
        )
        if (!authenticatedUid.isNullOrBlank()) {
            scope.launch(Dispatchers.IO) {
                try {
                    repository.firestoreBuildingRepo.saveResidentProfile(
                        ResidentProfile(
                            userId = authenticatedUid,
                            name = unit.residentName,
                            phone = unit.residentPhone,
                            unitId = unit.id,
                            unitNumber = unit.unitNumber,
                            buildingId = bldId,
                            role = "RESIDENT",
                            qrAccessCode = qrPayload,
                            qrGeneratedAt = System.currentTimeMillis()
                        )
                    )
                } catch (_: Exception) {
                }
            }
        }
        return qrPayload
    }

    fun regenerateResidentQr(
        building: BuildingEntity?,
        unit: UnitEntity,
        onComplete: (String) -> Unit
    ) {
        val bldId = building?.id.orEmpty()
        val authenticatedUid = repository.firebaseAuthManager.currentUser?.uid
        val qrUserId = authenticatedUid ?: unit.id
        val newQr = repository.relay.generateResidentAccessQr(
            buildingId = bldId,
            unitNumber = unit.unitNumber,
            userId = qrUserId,
            residentName = unit.residentName,
            accessSecret = UUID.randomUUID().toString().take(10),
            generatedAt = System.currentTimeMillis()
        )
        if (authenticatedUid.isNullOrBlank()) {
            onMessage("کد جدید دسترسی ساکن تولید شد (محلی).")
            onComplete(newQr)
            return
        }
        scope.launch(Dispatchers.IO) {
            try {
                repository.firestoreBuildingRepo.saveResidentProfile(
                    ResidentProfile(
                        userId = authenticatedUid,
                        name = unit.residentName,
                        phone = unit.residentPhone,
                        unitId = unit.id,
                        unitNumber = unit.unitNumber,
                        buildingId = bldId,
                        role = "RESIDENT",
                        qrAccessCode = newQr,
                        qrGeneratedAt = System.currentTimeMillis()
                    )
                )
                withContext(Dispatchers.Main) {
                    onMessage("کد QR دسترسی ساکن در پروفایل ابری Firestore به‌روزرسانی شد.")
                    onComplete(newQr)
                }
            } catch (_: Exception) {
                withContext(Dispatchers.Main) {
                    onMessage("کد جدید دسترسی ساکن تولید شد (محلی).")
                    onComplete(newQr)
                }
            }
        }
    }

    fun processResidentQrActivation(
        qrContent: String,
        building: BuildingEntity?,
        unitNumber: Int,
        residentName: String,
        phone: String,
        onSuccess: (unitId: String) -> Unit = {},
        onError: (errorMessage: String) -> Unit = {}
    ) {
        scope.launch {
            val trimmedInput = qrContent.trim()
            val configPayload = repository.getBuildingConfig()?.activeQrPayload ?: building?.activeQrPayload
            var result: QrInvitationData = repository.relay.parseInvitationQr(trimmedInput, configPayload)
            if (!result.isValid && trimmedInput.uppercase(java.util.Locale.US).startsWith("PARMIS-")) {
                if (repository.firebaseAuthManager.currentUser != null) {
                    val cloudLookup = repository.crossDevice.lookupCloudInviteCode(trimmedInput)
                    if (cloudLookup.found && cloudLookup.invitation != null) {
                        result = cloudLookup.invitation
                    } else if (!cloudLookup.errorMessage.isNullOrBlank()) {
                        onMessage(cloudLookup.errorMessage)
                        onError(cloudLookup.errorMessage)
                        return@launch
                    }
                } else {
                    val signInRequiredMsg = "برای بازیابی کد دعوت کوتاه «$trimmedInput» از سرور، ابتدا با حساب گوگل وارد شوید یا لینک کامل / کد QR را اسکن کنید."
                    onMessage(signInRequiredMsg)
                    onError(signInRequiredMsg)
                    return@launch
                }
            }

            if (!result.isValid) {
                val err = result.errorMessage ?: "کد یا لینک دعوت نامعتبر است."
                onMessage(err)
                onError(err)
                return@launch
            }

            val resolvedBuilding = building ?: repository.getPrimaryBuildingSnapshot()
            val expectedBuildingId = resolvedBuilding?.id?.takeIf { it.isNotBlank() }
            if (expectedBuildingId != null && result.buildingId.isNotBlank() && result.buildingId != expectedBuildingId) {
                val err = "خطا: این دعوت‌نامه مربوط به ساختمان «${result.buildingName}» (${result.buildingId}) است و با ساختمان فعلی ($expectedBuildingId) همخوانی ندارد."
                onMessage(err)
                onError(err)
                return@launch
            }

            if (System.currentTimeMillis() > result.expiresAt) {
                val err = "مهلت اعتبار این کد یا لینک دعوت به پایان رسیده است."
                onMessage(err)
                onError(err)
                return@launch
            }

            if (unitNumber <= 0 || residentName.isBlank() || phone.isBlank()) {
                val err = "لطفاً شماره واحد، نام ساکن و شماره تماس معتبر را وارد کنید."
                onMessage(err)
                onError(err)
                return@launch
            }

            val targetBuildingId = expectedBuildingId ?: result.buildingId.ifBlank { "bld-${UUID.randomUUID().toString().take(8)}" }
            val isCrossDeviceJoin = resolvedBuilding == null
            if (isCrossDeviceJoin) {
                val targetBuildingName = result.buildingName.ifBlank { "ساختمان عضویت‌شده" }
                val bootstrappedConfig = BuildingConfigEntity(
                    id = "primary_building",
                    domainBuildingId = targetBuildingId,
                    buildingName = targetBuildingName,
                    totalUnits = unitNumber.coerceAtLeast(1),
                    relaySyncToken = result.securityToken,
                    activeQrPayload = result.rawPayload.ifBlank { trimmedInput },
                    qrGeneratedAt = result.generatedAt,
                    qrExpiresAt = result.expiresAt,
                    qrRelayToken = result.securityToken,
                    qrDescription = "ساختمان متصل‌شده از طریق دعوت‌نامه QR",
                    updatedAt = System.currentTimeMillis()
                )
                repository.crossDevice.saveJoinedBuildingLocalOnly(bootstrappedConfig)
                repository.authPreferences.setBuildingSetupCompleted(true)
            }

            val existingUnit = repository.getUnitByNumber(unitNumber)
            if (existingUnit != null) {
                val isPlaceholder = existingUnit.residentName.isBlank() ||
                    existingUnit.residentName.contains("ثبت نشده")
                if (!isPlaceholder && existingUnit.membershipStatus.equals("Active", ignoreCase = true)) {
                    val err = "واحد $unitNumber قبلاً توسط ساکن فعال دیگری ثبت شده است. برای ویرایش یا جابه‌جایی با مدیر ساختمان هماهنگ کنید."
                    onMessage(err)
                    onError(err)
                    return@launch
                }
            }

            val cleanName = residentName.trim()
            val cleanPhone = phone.trim()
            val finalUnitId = existingUnit?.id ?: "${targetBuildingId}_unit_$unitNumber"
            val unitEntity = (existingUnit ?: UnitEntity(
                id = finalUnitId,
                buildingId = targetBuildingId,
                unitNumber = unitNumber,
                residentName = cleanName,
                residentPhone = cleanPhone,
                floorNumber = (unitNumber + 1) / 2,
                areaSqm = 100.0
            )).copy(
                buildingId = targetBuildingId,
                residentName = cleanName,
                residentPhone = cleanPhone,
                membershipStatus = "Pending"
            )
            repository.crossDevice.upsertJoinedUnitLocalOnly(unitEntity)

            repository.saveResidentInfo(
                com.example.data.model.ResidentInfoEntity(
                    id = "res-$finalUnitId",
                    buildingId = targetBuildingId,
                    unitId = finalUnitId,
                    unitNumber = unitNumber,
                    fullName = cleanName,
                    phoneNumber = cleanPhone,
                    residencyType = "RESIDENT",
                    occupantCount = unitEntity.personCount,
                    isPrimaryContact = true,
                    isOfflineAvailable = true,
                    lastCachedTimestamp = System.currentTimeMillis(),
                    syncStatus = "PENDING_SYNC"
                )
            )

            repository.authPreferences.setResidentQrActivated(finalUnitId, true)
            repository.authPreferences.savePendingCloudJoinRequest(
                buildingId = targetBuildingId,
                inviteToken = result.securityToken,
                residentName = cleanName,
                residentPhone = cleanPhone,
                unitNumber = unitNumber,
                unitId = finalUnitId,
                requestedRole = "RESIDENT"
            )

            var cloudStatusNote = ""
            if (repository.firebaseAuthManager.currentUser != null && result.securityToken.isNotBlank()) {
                val submitResult = repository.crossDevice.submitCloudJoinRequest(
                    buildingId = targetBuildingId,
                    inviteToken = result.securityToken,
                    residentName = cleanName,
                    residentPhone = cleanPhone,
                    unitNumber = unitNumber,
                    requestedRole = "RESIDENT"
                )
                cloudStatusNote = if (submitResult.isSuccess) {
                    repository.authPreferences.clearPendingCloudJoinRequest()
                    " درخواست عضویت به سرور و گوشی مدیر ارسال شد."
                } else {
                    val errText = submitResult.exceptionOrNull()?.message.orEmpty()
                    if (errText.contains("PERMISSION_DENIED", ignoreCase = true)) {
                        " کد دعوت روی سرور منقضی یا غیرفعال شده است؛ از مدیر بخواهید روی گوشی خود همگام‌سازی ابری را بزند یا کد QR جدید بسازد."
                    } else {
                        " ارسال به سرور موقتاً ناموفق بود (${submitResult.exceptionOrNull()?.localizedMessage ?: "خطای شبکه"})؛ سامانه به‌طور خودکار دوباره به مدیر ارسال می‌کند."
                    }
                }
            } else {
                cloudStatusNote = " برای ارسال آنلاین درخواست به گوشی مدیر، اکنون با حساب گوگل وارد شوید."
            }

            repository.recordAuditLog(
                buildingId = targetBuildingId,
                actionType = "RESIDENT_QR_FIRST_LOGIN",
                description = "واحد $unitNumber ($cleanName) با دعوت‌نامه معتبر مدیر (${result.inviteCode.ifBlank { result.buildingId }}) در انتظار تأیید مدیر ثبت شد.",
                performedBy = "ساکن واحد $unitNumber",
                details = "شناسه ساختمان: $targetBuildingId | وضعیت: Pending"
            )
            onMessage("دعوت‌نامه «${result.buildingName}» تأیید شد!$cloudStatusNote")
            onSuccess(finalUnitId)
        }
    }
}
