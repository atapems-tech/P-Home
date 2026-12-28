package com.example.ui.viewmodel

import com.example.data.model.AnnouncementEntity
import com.example.data.model.BuildingConfigEntity
import com.example.data.model.BuildingEntity
import com.example.data.model.ChargeRuleEntity
import com.example.data.model.ExpenseEntity
import com.example.data.model.FinancialPeriodEntity
import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.UnitEntity
import com.example.data.model.VisitorLogEntity
import com.example.data.repository.BuildingRepository
import com.example.data.sync.FirestoreSyncSummary
import com.example.util.AnnouncementNotificationHelper
import com.example.util.PersianDateUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * دستیار عملیات مالی، تنظیمات ساختمان، تیکت‌ها، تردد مراجعان و همگام‌سازی Room/Firestore
 */
class BuildingOperationsHelper(
    private val repository: BuildingRepository,
    private val scope: CoroutineScope,
    private val onMessage: (String) -> Unit
) {
    fun saveBuildingSettings(
        currentBld: BuildingEntity?,
        currentConfig: BuildingConfigEntity?,
        currentRule: ChargeRuleEntity?,
        qrToPreserve: ManagerQrState?,
        name: String,
        address: String,
        totalUnits: Int,
        totalAreaSqm: Double,
        managerPhone: String,
        rules: String,
        calculationFormula: String,
        baseAmount: Long,
        ratePerSqm: Long,
        ratePerPerson: Long,
        billingCycle: String,
        managerName: String,
        totalFloors: Int,
        latitude: Double? = null,
        longitude: Double? = null,
        onSetupCompleted: () -> Unit = {}
    ) {
        scope.launch {
            val bld = currentBld ?: repository.getPrimaryBuildingSnapshot() ?: BuildingEntity(
                id = "bld-${UUID.randomUUID().toString().take(8)}",
                name = name,
                address = address,
                totalUnits = totalUnits,
                managerPhone = managerPhone
            )
            val resolvedConfig = currentConfig ?: repository.getBuildingConfig()
            val resolvedRule = currentRule ?: repository.getChargeRuleSnapshot(bld.id)
            val updatedBld = bld.copy(
                name = name,
                address = address,
                totalUnits = totalUnits,
                totalAreaSqm = totalAreaSqm,
                managerPhone = managerPhone,
                rules = rules,
                baseCharge = baseAmount,
                chargeCalculationType = calculationFormula,
                ratePerSqm = ratePerSqm,
                ratePerPerson = ratePerPerson,
                managerName = if (managerName.isNotBlank()) managerName else bld.managerName,
                totalFloors = if (totalFloors > 0) totalFloors else bld.totalFloors,
                latitude = latitude ?: bld.latitude,
                longitude = longitude ?: bld.longitude
            )
            repository.updateBuilding(updatedBld)

            val updatedConfig = BuildingConfigEntity(
                id = resolvedConfig?.id ?: "primary_building",
                domainBuildingId = bld.id,
                buildingName = name,
                address = address,
                totalFloors = if (totalFloors > 0) totalFloors else (resolvedConfig?.totalFloors ?: bld.totalFloors),
                totalUnits = totalUnits,
                totalAreaSqm = totalAreaSqm,
                managerName = if (managerName.isNotBlank()) managerName else (resolvedConfig?.managerName ?: bld.managerName),
                managerPhone = managerPhone,
                rules = rules,
                chargeCalculationType = calculationFormula,
                baseCharge = baseAmount,
                ratePerSqm = ratePerSqm,
                ratePerPerson = ratePerPerson,
                billingCycle = billingCycle,
                periodStartDate = bld.periodStartDate,
                periodEndDate = bld.periodEndDate,
                relaySyncToken = bld.relaySyncToken,
                activeQrPayload = qrToPreserve?.payload ?: resolvedConfig?.activeQrPayload ?: bld.activeQrPayload,
                qrGeneratedAt = qrToPreserve?.generatedAt ?: resolvedConfig?.qrGeneratedAt ?: bld.qrGeneratedAt,
                qrExpiresAt = qrToPreserve?.expiresAt ?: resolvedConfig?.qrExpiresAt ?: bld.qrExpiresAt,
                qrRelayToken = qrToPreserve?.relayToken ?: resolvedConfig?.qrRelayToken ?: bld.qrRelayToken,
                qrDescription = "کد QR دعوت معتبر ۲۴ ساعته",
                isManagerOnline = repository.relay.isManagerOnline.value,
                lastSyncTimestamp = repository.relay.lastSyncTimestamp.value,
                updatedAt = System.currentTimeMillis()
            )
            repository.saveBuildingConfig(updatedConfig, updatedBld.latitude, updatedBld.longitude)

            val updatedRule = resolvedRule?.copy(
                calculationFormula = calculationFormula,
                baseAmount = baseAmount,
                ratePerSqm = ratePerSqm,
                ratePerPerson = ratePerPerson,
                billingCycle = billingCycle
            ) ?: ChargeRuleEntity(
                buildingId = bld.id,
                calculationFormula = calculationFormula,
                baseAmount = baseAmount,
                ratePerSqm = ratePerSqm,
                ratePerPerson = ratePerPerson,
                billingCycle = billingCycle
            )
            repository.updateChargeRule(updatedRule)

            repository.authPreferences.setBuildingSetupCompleted(true)
            onSetupCompleted()

            repository.recordAuditLog(
                buildingId = bld.id,
                actionType = "BUILDING_SPECS_UPDATED",
                description = "مشخصات و اطلاعات ساختمان «$name» ثبت و به‌روزرسانی شد.",
                performedBy = "مدیر ساختمان",
                details = "فرمول شارژ: $calculationFormula | تعداد واحدها: $totalUnits"
            )
            onMessage("تنظیمات و مشخصات ساختمان با موفقیت ثبت و ذخیره شد.")
        }
    }

    fun saveFinancialPeriod(
        bldId: String,
        current: FinancialPeriodEntity?,
        periodName: String,
        startDate: String,
        endDate: String,
        status: String
    ) {
        scope.launch {
            if (current != null) {
                repository.updateFinancialPeriod(
                    current.copy(
                        periodName = periodName,
                        startDate = startDate,
                        endDate = endDate,
                        status = status
                    )
                )
            } else {
                repository.createFinancialPeriod(
                    FinancialPeriodEntity(
                        buildingId = bldId,
                        periodName = periodName,
                        startDate = startDate,
                        endDate = endDate,
                        status = status
                    )
                )
            }
            onMessage("دوره مالی ساختمان به‌روزرسانی شد.")
        }
    }

    fun addExpense(
        buildingId: String,
        title: String,
        category: String,
        amount: Long,
        date: String,
        description: String,
        vendor: String,
        receiptNo: String
    ) {
        scope.launch {
            val expense = ExpenseEntity(
                buildingId = buildingId,
                title = title,
                category = category,
                amount = amount,
                date = date,
                invoiceAttachment = receiptNo,
                recordedBy = "مدیر ساختمان",
                description = description,
                vendorName = vendor,
                receiptNumber = receiptNo
            )
            repository.recordExpense(expense)
            onMessage("هزینه «$title» به مبلغ ${"%,d تومان".format(amount)} ثبت شد.")
        }
    }

    fun addBuildingUnit(
        bldId: String,
        role: UserRole,
        unitNumber: Int,
        floorNumber: Int,
        residentName: String,
        residentPhone: String,
        areaSqm: Double,
        personCount: Int,
        initialDebt: Long,
        onUnitCreated: (UnitEntity) -> Unit = {}
    ) {
        scope.launch {
            val newUnit = UnitEntity(
                id = UUID.randomUUID().toString(),
                buildingId = bldId,
                unitNumber = unitNumber,
                residentName = residentName,
                residentPhone = residentPhone,
                areaSqm = areaSqm,
                personCount = personCount,
                membershipStatus = "Active",
                floorNumber = floorNumber,
                currentDebt = initialDebt,
                secretAccessKey = UUID.randomUUID().toString().take(8)
            )
            val result = repository.addUnitWithFirestoreSync(
                unit = newUnit,
                buildingId = bldId,
                creatorId = if (role == UserRole.MANAGER) "مدیر ساختمان" else "مدیر سیستم"
            )
            onUnitCreated(newUnit)
            onMessage(
                if (result.isSuccess) {
                    "واحد شماره ${com.example.util.PersianDateUtil.formatInt(unitNumber)} با موفقیت در فضای ابری و حافظه محلی ذخیره شد."
                } else {
                    "واحد شماره ${com.example.util.PersianDateUtil.formatInt(unitNumber)} در حافظه محلی ذخیره شد (وضعیت ابری: در صف همگام‌سازی)."
                }
            )
        }
    }

    fun addBuildingUnitsBatch(
        bldId: String,
        role: UserRole,
        specs: List<com.example.ui.components.BulkUnitSpec>,
        onUnitCreated: (UnitEntity, com.example.ui.components.BulkUnitSpec) -> Unit = { _, _ -> }
    ) {
        if (specs.isEmpty()) return
        scope.launch {
            val creator = if (role == UserRole.MANAGER) "مدیر ساختمان" else "مدیر سیستم"
            var successCount = 0
            specs.forEach { spec ->
                val newUnit = UnitEntity(
                    id = UUID.randomUUID().toString(),
                    buildingId = bldId,
                    unitNumber = spec.unitNumber,
                    residentName = "واحد ${com.example.util.PersianDateUtil.formatInt(spec.unitNumber)} (تخلیه)",
                    residentPhone = "-",
                    areaSqm = spec.areaSqm,
                    personCount = spec.personCount,
                    membershipStatus = "Active",
                    floorNumber = spec.floorNumber,
                    currentDebt = 0L,
                    secretAccessKey = UUID.randomUUID().toString().take(8)
                )
                val result = repository.addUnitWithFirestoreSync(
                    unit = newUnit,
                    buildingId = bldId,
                    creatorId = creator
                )
                onUnitCreated(newUnit, spec)
                if (result.isSuccess) successCount++
            }
            onMessage(
                "${com.example.util.PersianDateUtil.formatInt(specs.size)} واحد جدید ثبت شد (${com.example.util.PersianDateUtil.formatInt(successCount)} واحد همگام با فضای ابری)."
            )
        }
    }

    fun submitResidentTicket(
        buildingId: String,
        currentUnit: UnitEntity?,
        title: String,
        category: String,
        description: String,
        priority: String,
        attachmentImageUrl: String = "",
        onSubmitted: () -> Unit
    ) {
        scope.launch {
            val unit = currentUnit ?: return@launch
            val now = System.currentTimeMillis()
            val ticket = MaintenanceTicketEntity(
                buildingId = buildingId,
                unitId = unit.id,
                unitNumber = unit.unitNumber,
                residentName = unit.residentName,
                title = title,
                category = category,
                description = description,
                attachmentImageUrl = attachmentImageUrl.take(480),
                priority = priority,
                createdDate = PersianDateUtil.todayJalali(),
                supporterUnitsCsv = unit.unitNumber.toString(),
                supporterCount = 1,
                createdTimestamp = now,
                updatedAt = now
            )
            repository.createTicket(ticket)
            onSubmitted()
            onMessage("گزارش خرابی ثبت گردید و برای مدیر ارسال شد.")
        }
    }

    fun publishAnnouncement(
        buildingId: String,
        title: String,
        content: String,
        priority: String,
        displayRange: String = "",
        sendInstantNotification: Boolean = priority.equals("CRITICAL", true) || priority.equals("URGENT", true),
        onPublished: (AnnouncementEntity) -> Unit = {}
    ) {
        scope.launch {
            val scopeTag = if (sendInstantNotification) {
                AnnouncementNotificationHelper.SCOPE_ALL_INSTANT_PUSH
            } else {
                AnnouncementNotificationHelper.SCOPE_ALL
            }
            val now = System.currentTimeMillis()
            val entity = AnnouncementEntity(
                buildingId = buildingId,
                title = title.trim(),
                content = content.trim(),
                priority = priority,
                publishDate = PersianDateUtil.todayJalali(),
                displayRange = displayRange.trim().take(110),
                targetScope = scopeTag,
                createdTimestamp = now,
                updatedAt = now
            )
            repository.publishAnnouncement(entity)
            onPublished(entity)
            onMessage(
                if (sendInstantNotification) {
                    "اطلاعیه منتشر شد و اعلان فوری برای ساکنان صادر گردید."
                } else {
                    "اطلاعیه جدید با موفقیت در تابلو ساکنان منتشر شد."
                }
            )
        }
    }

    fun updateAnnouncement(
        existing: AnnouncementEntity,
        title: String,
        content: String,
        priority: String,
        displayRange: String = "",
        sendInstantNotification: Boolean = false,
        onUpdated: (AnnouncementEntity) -> Unit = {}
    ) {
        scope.launch {
            val scopeTag = if (sendInstantNotification) {
                AnnouncementNotificationHelper.SCOPE_ALL_INSTANT_PUSH
            } else {
                AnnouncementNotificationHelper.SCOPE_ALL
            }
            val updated = existing.copy(
                title = title.trim(),
                content = content.trim(),
                priority = priority,
                displayRange = displayRange.trim().take(110),
                targetScope = scopeTag,
                updatedAt = System.currentTimeMillis(),
                syncStatus = "PENDING_SYNC"
            )
            repository.publishAnnouncement(updated)
            onUpdated(updated)
            onMessage("تغییرات اطلاعیه با موفقیت ذخیره شد.")
        }
    }

    fun logVisitorEntry(
        bldId: String,
        units: List<UnitEntity>,
        unitNumber: Int,
        visitorName: String,
        visitorPhone: String,
        vehiclePlate: String,
        visitPurpose: String,
        hostResidentName: String,
        notes: String
    ) {
        val unit = units.find { it.unitNumber == unitNumber }
        val unitId = unit?.id ?: "${bldId}_unit_$unitNumber"
        val hostName = if (hostResidentName.isNotBlank()) hostResidentName else (unit?.residentName ?: "واحد $unitNumber")
        scope.launch {
            val log = repository.logVisitorEntry(
                buildingId = bldId,
                unitId = unitId,
                unitNumber = unitNumber,
                visitorName = visitorName,
                visitorPhone = visitorPhone,
                vehiclePlate = vehiclePlate,
                visitPurpose = visitPurpose,
                hostResidentName = hostName,
                entryMethod = "MANUAL_LOG",
                notes = notes
            )
            onMessage("ورود مراجع «$visitorName» به مقصد واحد $unitNumber ثبت شد (${log.visitorPassCode}).")
        }
    }

    fun saveResidentInfo(
        bldId: String,
        units: List<UnitEntity>,
        unitNumber: Int,
        fullName: String,
        phone: String,
        nationalId: String,
        emergencyContact: String,
        vehiclePlate: String,
        residencyType: String,
        occupants: Int
    ) {
        val unit = units.find { it.unitNumber == unitNumber }
        val unitId = unit?.id ?: "${bldId}_unit_$unitNumber"
        val entity = ResidentInfoEntity(
            buildingId = bldId,
            unitId = unitId,
            unitNumber = unitNumber,
            fullName = fullName,
            phoneNumber = phone,
            nationalId = nationalId,
            emergencyContact = emergencyContact,
            vehiclePlate = vehiclePlate,
            residencyType = residencyType,
            occupantCount = occupants,
            isPrimaryContact = true,
            isOfflineAvailable = true,
            lastCachedTimestamp = System.currentTimeMillis()
        )
        scope.launch {
            repository.saveResidentInfo(entity)
            if (unit != null) {
                repository.updateUnit(
                    unit.copy(
                        residentName = fullName,
                        residentPhone = phone,
                        personCount = occupants
                    )
                )
            }
            onMessage("مشخصات ساکن واحد $unitNumber در پایگاه محلی Room ذخیره و به‌روزرسانی شد.")
        }
    }

    fun generateVisitorAccessPass(
        bldId: String,
        units: List<UnitEntity>,
        unitNumber: Int,
        visitorName: String,
        visitorPhone: String,
        vehiclePlate: String,
        visitPurpose: String,
        validHours: Int,
        notes: String,
        onPassGenerated: (VisitorLogEntity, String) -> Unit
    ) {
        val unit = units.find { it.unitNumber == unitNumber }
        val unitId = unit?.id ?: "${bldId}_unit_$unitNumber"
        val hostName = unit?.residentName ?: "ساکن واحد $unitNumber"
        scope.launch {
            val log = repository.preRegisterVisitor(
                buildingId = bldId,
                unitId = unitId,
                unitNumber = unitNumber,
                visitorName = visitorName,
                visitorPhone = visitorPhone,
                vehiclePlate = vehiclePlate,
                visitPurpose = visitPurpose,
                hostResidentName = hostName,
                notes = notes,
                validHours = validHours
            )
            val validUntil = log.entryTimestamp + (validHours * 60 * 60 * 1000L)
            val qrPayload = repository.relay.generateVisitorPassQr(
                buildingId = bldId,
                passCode = log.visitorPassCode,
                unitNumber = unitNumber,
                visitorName = visitorName,
                purpose = visitPurpose,
                validUntilTimestamp = validUntil
            )
            onMessage("کد دسترسی تردد مهمان «$visitorName» با موفقیت صادر گردید (${log.visitorPassCode}).")
            onPassGenerated(log, qrPayload)
        }
    }

    fun approveMembership(unitId: String, unitNumber: Int, residentName: String) {
        scope.launch {
            repository.authPreferences.removeNotifiedPendingUnitKeysForUnit(unitId)
            repository.approveUnitMembership(unitId, unitNumber, residentName)
            val bldId = repository.getPrimaryBuildingSnapshot()?.id.orEmpty()
            if (bldId.isNotBlank() && repository.firebaseAuthManager.currentUser != null) {
                repository.crossDevice.approveMemberInCloud(bldId, unitId, unitNumber)
                repository.performFirestoreSync(bldId)
                onMessage("عضویت واحد $unitNumber ($residentName) تأیید و دسترسی ابری با سرور همگام شد.")
            } else {
                onMessage("عضویت واحد $unitNumber ($residentName) تأیید شد.")
            }
        }
    }

    fun rejectMembership(unitId: String, unitNumber: Int, residentName: String) {
        scope.launch {
            repository.authPreferences.removeNotifiedPendingUnitKeysForUnit(unitId)
            repository.rejectUnitMembership(unitId, unitNumber, residentName)
            val bldId = repository.getPrimaryBuildingSnapshot()?.id.orEmpty()
            if (bldId.isNotBlank() && repository.firebaseAuthManager.currentUser != null) {
                runCatching {
                    repository.crossDevice.rejectMemberInCloud(bldId, unitId, unitNumber)
                }
            }
            onMessage("درخواست عضویت واحد $unitNumber رد/تعلیق شد.")
        }
    }

    fun deleteExpense(expense: ExpenseEntity) {
        scope.launch {
            repository.deleteExpense(expense.id, expense.title)
            onMessage("هزینه «${expense.title}» حذف گردید.")
        }
    }

    fun approvePayment(paymentId: String, managerNote: String? = null) {
        scope.launch {
            repository.approvePaymentReceipt(paymentId, managerNote)
            onMessage("فیش پرداخت با موفقیت تأیید شد و از بدهی واحد کسر گردید.")
        }
    }

    fun rejectPayment(paymentId: String, reason: String) {
        scope.launch {
            repository.rejectPaymentReceipt(paymentId, reason)
            onMessage("فیش پرداخت رد شد.")
        }
    }

    fun respondToTicket(ticketId: String, status: String, response: String) {
        scope.launch {
            val resolvedDate = if (status.equals("Resolved", ignoreCase = true)) PersianDateUtil.todayJalali() else null
            repository.updateTicketStatus(ticketId, status, response, resolvedDate)
            onMessage("پاسخ مدیر برای درخواست ثبت شد.")
        }
    }

    fun deleteAnnouncement(id: String) {
        scope.launch {
            repository.deleteAnnouncement(id)
            onMessage("اطلاعیه حذف شد.")
        }
    }

    fun submitResidentPayment(
        bldId: String,
        unit: UnitEntity?,
        amount: Long,
        trackingNumber: String,
        date: String,
        note: String,
        receiptImageUrl: String = "",
        paymentMethod: String = "CARD_TO_CARD",
        onSubmitted: () -> Unit
    ) {
        if (unit == null) return
        scope.launch {
            repository.submitPaymentReceipt(
                buildingId = bldId,
                unitId = unit.id,
                unitNumber = unit.unitNumber,
                residentName = unit.residentName,
                amount = amount,
                paymentDate = date,
                trackingNumber = trackingNumber,
                note = note,
                receiptImageUrl = receiptImageUrl,
                paymentMethod = paymentMethod,
                autoApprove = false
            )
            onSubmitted()
            onMessage("رسید بانکی شما ثبت شد و پس از بررسی توسط مدیر تأیید خواهد شد.")
        }
    }

    fun submitManagerPaymentForUnit(
        bldId: String,
        unit: UnitEntity?,
        amount: Long,
        trackingNumber: String,
        date: String,
        note: String,
        receiptImageUrl: String = "",
        paymentMethod: String = "CARD_TO_CARD",
        autoApprove: Boolean = true,
        onSubmitted: () -> Unit = {}
    ) {
        if (unit == null) return
        scope.launch {
            repository.submitPaymentReceipt(
                buildingId = bldId,
                unitId = unit.id,
                unitNumber = unit.unitNumber,
                residentName = unit.residentName,
                amount = amount,
                paymentDate = date,
                trackingNumber = trackingNumber,
                note = note,
                receiptImageUrl = receiptImageUrl,
                paymentMethod = paymentMethod,
                autoApprove = autoApprove,
                submittedByLabel = "مدیر ساختمان"
            )
            onSubmitted()
            onMessage(
                if (autoApprove) {
                    "رسید بانکی واحد ${unit.unitNumber} ثبت و از بدهی شارژ کسر شد."
                } else {
                    "رسید بانکی واحد ${unit.unitNumber} در وضعیت در انتظار ثبت شد."
                }
            )
        }
    }

    fun recordVisitorExit(logId: String) {
        scope.launch {
            repository.recordVisitorExit(logId)
            onMessage("خروج مراجع در دیتابیس محلی ثبت گردید.")
        }
    }

    fun triggerUnifiedSync(
        buildingId: String,
        isSyncingState: MutableStateFlow<Boolean>,
        summaryState: MutableStateFlow<FirestoreSyncSummary?>
    ) {
        if (isSyncingState.value) return
        isSyncingState.value = true
        scope.launch {
            try {
                val localResult = repository.triggerBidirectionalSync()
                val targetBuildingId = buildingId.ifBlank { repository.getPrimaryBuildingSnapshot()?.id.orEmpty() }
                val hasCloudUser = repository.firebaseAuthManager.currentUser != null
                if (hasCloudUser && targetBuildingId.isNotBlank()) {
                    val flushResult = com.example.data.sync.OfflineSyncQueueStore.flushQueue(
                        context = repository.authPreferences.context,
                        buildingId = targetBuildingId
                    )
                    val cloudSummary = repository.performFirestoreSync(targetBuildingId)
                    summaryState.value = cloudSummary
                    if (cloudSummary.errors.isEmpty() && flushResult.failedCount == 0) {
                        com.example.data.sync.OfflineSyncQueueStore.clearSyncError()
                        onMessage(
                            "همگام‌سازی یکپارچه انجام شد (ارسال ابری: ${cloudSummary.uploadedCount + flushResult.flushedCount}، دریافت: ${cloudSummary.downloadedCount})."
                        )
                    } else {
                        val errText = cloudSummary.errors.firstOrNull()
                            ?: flushResult.lastError
                            ?: "همگام‌سازی ابری با خطا مواجه شد."
                        com.example.data.sync.OfflineSyncQueueStore.reportRealtimeError("سامانه", errText)
                        onMessage(errText)
                    }
                } else {
                    if (!localResult.success && !localResult.message.isNullOrBlank() &&
                        !localResult.message.contains("ابتدا اطلاعات ساختمان", ignoreCase = true)
                    ) {
                        com.example.data.sync.OfflineSyncQueueStore.reportRealtimeError("سرور محلی", localResult.message)
                    }
                    onMessage(
                        if (localResult.success) {
                            "همگام‌سازی محلی انجام شد (${localResult.visitorLogsUploaded} لاگ ارسال و ${localResult.residentsDownloaded} ساکن به‌روزرسانی شد)."
                        } else {
                            localResult.message ?: "خطا در برقراری ارتباط با سرور."
                        }
                    )
                }
            } catch (e: Exception) {
                val msg = "خطا در همگام‌سازی یکپارچه: ${e.message ?: "خطای ناشناخته"}"
                com.example.data.sync.OfflineSyncQueueStore.reportRealtimeError("سامانه", e.message)
                onMessage(msg)
            } finally {
                isSyncingState.value = false
            }
        }
    }
}
