package com.example.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AnnouncementEntity
import com.example.data.model.BuildingEntity
import com.example.data.model.ChargeRuleEntity
import com.example.data.model.FinancialPeriodEntity
import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.ScheduledServiceEntity
import com.example.data.model.ServiceOfferEntity
import com.example.data.model.TechnicianEntity
import com.example.data.model.UnitEntity
import com.example.data.model.VisitorLogEntity
import com.example.data.repository.AccountingEnhancementsStore
import com.example.data.repository.BuildingOperationsStore
import com.example.data.repository.CommunityHubStore
import com.example.data.security.AccessEvaluation
import com.example.data.security.BuildingFinancePolicy
import com.example.data.security.BuildingFinancePolicyStore
import com.example.data.security.DataGovernancePolicy
import com.example.data.security.DataGovernancePolicyStore
import com.example.data.sync.DataGovernanceCloudSync
import com.example.data.repository.AnnouncementExtras
import com.example.data.repository.AnnouncementExtrasStore
import com.example.data.repository.MaintenanceEnhancementsStore
import com.example.data.repository.OrderChatStore
import com.example.data.repository.OverdueReminderStore
import com.example.data.repository.PartWarrantyRecord
import com.example.data.repository.ReminderTriggerType
import com.example.data.repository.TechnicianReview
import com.example.data.sync.AnnouncementExtrasCloudSync
import com.example.data.sync.CommunityAndFinanceCloudSync
import com.example.data.sync.FirestoreSyncSummary
import com.example.data.sync.OperationsAndAccountingCloudSync
import com.example.data.sync.OrderChatCloudSync
import com.example.data.sync.SyncState
import com.example.ui.viewmodel.BuildingViewModel
import com.example.ui.viewmodel.ManagerTab
import com.example.ui.viewmodel.UserRole
import com.example.util.AdvancedFinancialReportExporter
import com.example.util.AnnouncementNotificationHelper
import com.example.util.FinancialRangeAnalytics
import com.example.util.FinancialReportExporter
import com.example.util.OverdueReminderEngine
import com.example.util.PersianDateUtil
import com.example.util.ShamsiDateRange
import com.example.util.ShamsiRangePreset
import com.example.util.UnitStatementExporter

data class AppModalDialogsState(
    val showAddUnitDialog: Boolean = false,
    val showBuildingSettingsDialog: Boolean = false,
    val buildingSettingsInitialTab: Int = 0,
    val showAddExpenseDialog: Boolean = false,
    val showNewPaymentDialog: Boolean = false,
    val preselectedPaymentUnitId: String? = null,
    val showNewTicketDialog: Boolean = false,
    val showNewAnnouncementDialog: Boolean = false,
    val editingAnnouncement: AnnouncementEntity? = null,
    val showQrInviteDialog: Boolean = false,
    val showQrJoinDialog: Boolean = false,
    val prefillJoinInvite: String? = null,
    val showServerStatusDialog: Boolean = false,
    val showNetworkDiagnosticsDialog: Boolean = false,
    val showSecurityDialog: Boolean = false,
    val showVisitorManagementDialog: Boolean = false,
    val showVisitorPassQrDialog: Boolean = false,
    val showBiometricAuthForManagerDashboard: Boolean = false,
    val showManagerAccessScanner: Boolean = false,
    val showResidentPersonalQrDialog: Boolean = false,
    val showCreateRepairOrderDialog: Boolean = false,
    val showSuperappCatalogDialog: Boolean = false,
    val prefillCatalogCategory: String? = null,
    val prefillCatalogSubIds: List<String> = emptyList(),
    val prefillHandymanMode: Boolean = false,
    val repeatingRepairOrder: RepairOrderEntity? = null,
    val showTechnicianRegistrationDialog: Boolean = false,
    val editingTechnician: TechnicianEntity? = null,
    val showTechnicianRosterDialog: Boolean = false,
    val convertingTicketToOrder: MaintenanceTicketEntity? = null,
    val activeManagerRepairOrder: RepairOrderEntity? = null,
    val activeResidentRepairOrder: RepairOrderEntity? = null,
    val reviewingPayment: PaymentReceiptEntity? = null,
    val reviewingTicket: MaintenanceTicketEntity? = null,
    val editingUnit: UnitEntity? = null,
    val showScheduledServiceDialog: Boolean = false,
    val editingScheduledService: ScheduledServiceEntity? = null,
    val showPresetServicesDialog: Boolean = false,
    val showServiceOfferEditorDialog: Boolean = false,
    val editingServiceOffer: ServiceOfferEntity? = null,
    val bookingServiceOffer: ServiceOfferEntity? = null,
    val showAiAssistantDialog: Boolean = false,
    val showFinancePolicyDialog: Boolean = false,
    val showNewPollDialog: Boolean = false,
    val showShareFinanceReportDialog: Boolean = false,
    val reportInitialRange: ShamsiDateRange? = null,
    val statementUnit: UnitEntity? = null,
    val debtSplitUnit: UnitEntity? = null,
    val showRecurringExpensesDialog: Boolean = false,
    val showEmergencyContactsDialog: Boolean = false,
    val handoverUnit: UnitEntity? = null,
    val showReserveFundDialog: Boolean = false,
    val showDocumentsArchiveDialog: Boolean = false,
    val showBulkAddUnitsDialog: Boolean = false,
    val showResidentProfileRequestDialog: Boolean = false,
    val showOverdueReminderSettingsDialog: Boolean = false,
    val showOverdueReminderDispatchDialog: Boolean = false,
    val showOverdueReminderHistoryDialog: Boolean = false,
    val showAddEditWarrantyDialog: Boolean = false,
    val editingWarranty: PartWarrantyRecord? = null,
    val warrantyPrefillOrder: RepairOrderEntity? = null,
    val ratingRepairOrder: RepairOrderEntity? = null,
    val viewingTechnicianProfile: TechnicianEntity? = null,
    val editingTechnicianResume: TechnicianEntity? = null,
    val ratingTechnician: TechnicianEntity? = null,
    val showUnifiedNotificationCenter: Boolean = false,
    val showMaintenanceReminderSettingsDialog: Boolean = false,
    val showDataGovernancePolicyDialog: Boolean = false,
    val prefillRegistrationFeePayment: Boolean = false,
    val pendingUnlockEvaluation: AccessEvaluation? = null,
    val pendingUnlockSubject: String = "",
    val activeChatOrder: RepairOrderEntity? = null
)

@Composable
fun AppModalDialogsHost(
    state: AppModalDialogsState,
    onStateChange: (AppModalDialogsState) -> Unit,
    viewModel: BuildingViewModel,
    currentRole: UserRole,
    building: BuildingEntity?,
    chargeRule: ChargeRuleEntity?,
    currentFinancialPeriod: FinancialPeriodEntity?,
    units: List<UnitEntity>,
    currentResidentUnit: UnitEntity?,
    cachedResidents: List<ResidentInfoEntity>,
    visitorLogs: List<VisitorLogEntity>,
    isManagerOnline: Boolean,
    syncState: SyncState,
    unsyncedRecordsCount: Int,
    lastSyncTimestamp: Long,
    isFirestoreSyncing: Boolean,
    firestoreSyncSummary: FirestoreSyncSummary?,
    isDarkTheme: Boolean,
    accountDisplayName: String?,
    isCloudConnected: Boolean = false,
    onConnectGoogleAccount: () -> Unit = {},
    financePolicyStore: BuildingFinancePolicyStore? = null,
    dataGovernanceStore: DataGovernancePolicyStore? = null,
    orderChatStore: OrderChatStore? = null,
    communityHubStore: CommunityHubStore? = null,
    accountingStore: AccountingEnhancementsStore? = null,
    operationsStore: BuildingOperationsStore? = null,
    announcementExtrasStore: AnnouncementExtrasStore? = null,
    overdueReminderStore: OverdueReminderStore? = null,
    maintenanceEnhancementsStore: MaintenanceEnhancementsStore? = null,
    notificationCenterItems: List<UnifiedNotificationItem> = emptyList(),
    notificationReadFingerprints: Map<String, String> = emptyMap(),
    onMarkNotificationRead: ((UnifiedNotificationItem) -> Unit)? = null,
    onMarkAllNotificationsRead: ((List<UnifiedNotificationItem>) -> Unit)? = null,
    onResetNotificationReadState: (() -> Unit)? = null,
    onNotificationCenterAction: (NotificationTargetAction) -> Unit = {}
) {
    val context = LocalContext.current
    val activeFinancePolicy = if (financePolicyStore != null) {
        financePolicyStore.policyFlow.collectAsStateWithLifecycle().value
    } else {
        BuildingFinancePolicy()
    }
    val activeGovernancePolicy = if (dataGovernanceStore != null) {
        dataGovernanceStore.policyFlow.collectAsStateWithLifecycle().value
    } else {
        DataGovernancePolicy()
    }
    val activeEntitlements = if (dataGovernanceStore != null) {
        dataGovernanceStore.entitlementsFlow.collectAsStateWithLifecycle().value
    } else {
        emptyMap()
    }

    if (state.showAddUnitDialog) {
        val nextUnitNumber = (units.maxOfOrNull { it.unitNumber } ?: 0) + 1
        val existingNumbers = remember(units) { units.map { it.unitNumber }.toSet() }
        val activeBuildingId = building?.id.orEmpty()
        AddUnitDialog(
            suggestedUnitNumber = nextUnitNumber,
            existingUnitNumbers = existingNumbers,
            calculatePreviewCharge = { area, persons ->
                viewModel.calculatePreviewMonthlyCharge(area, persons)
            },
            formatCurrency = { amount -> viewModel.formatCurrency(amount) },
            onDismiss = { onStateChange(state.copy(showAddUnitDialog = false)) },
            onConfirmAdvanced = { form ->
                if (!form.saveAndAddAnother) {
                    onStateChange(state.copy(showAddUnitDialog = false))
                }
                viewModel.addBuildingUnit(
                    unitNumber = form.unitNumber,
                    floorNumber = form.floorNumber,
                    residentName = form.primaryResidentName,
                    residentPhone = form.primaryResidentPhone,
                    areaSqm = form.areaSqm,
                    personCount = form.personCount,
                    initialDebt = form.initialDebt,
                    onUnitCreated = { createdUnit ->
                        if (accountingStore != null && form.hasExtraProfileData()) {
                            val bldId = createdUnit.buildingId.ifBlank { activeBuildingId }
                            val saved = accountingStore.saveDebtSplit(
                                bldId,
                                form.toUnitDebtSplit(createdUnit.id)
                            )
                            OperationsAndAccountingCloudSync.pushDebtSplit(context, bldId, saved)
                        }
                    }
                )
            }
        )
    }

    if (state.showAddExpenseDialog) {
        AddExpenseDialog(
            onDismiss = { onStateChange(state.copy(showAddExpenseDialog = false)) },
            onConfirm = { title, cat, amt, date, desc, vendor, rcpt ->
                viewModel.addExpense(title, cat, amt, date, desc, vendor, rcpt)
                onStateChange(state.copy(showAddExpenseDialog = false))
            }
        )
    }

    if (state.showNewPaymentDialog) {
        val isManagerMode = currentRole == UserRole.MANAGER
        val debt = currentResidentUnit?.currentDebt ?: 0L
        NewPaymentDialog(
            currentDebt = debt,
            managerName = building?.managerName.orEmpty(),
            managerPhone = building?.managerPhone.orEmpty(),
            isManagerMode = isManagerMode,
            units = units,
            preselectedUnitId = state.preselectedPaymentUnitId,
            suggestedChargeByUnit = { viewModel.calculateMonthlyChargeAmount(it) },
            financePolicy = activeFinancePolicy,
            registrationFeeAmount = activeGovernancePolicy.registrationFeeAmount,
            initialPurposeRegistrationFee = state.prefillRegistrationFeePayment,
            onCopiedFeedback = { msg -> viewModel.showMessage(msg) },
            onDismiss = {
                onStateChange(
                    state.copy(
                        showNewPaymentDialog = false,
                        preselectedPaymentUnitId = null,
                        prefillRegistrationFeePayment = false
                    )
                )
            },
            onSubmit = { amount, tracking, date, note, receiptImageUrl, paymentMethod, targetUnitId, autoApprove ->
                if (isManagerMode && !targetUnitId.isNullOrBlank()) {
                    viewModel.submitManagerPaymentForUnit(
                        unitId = targetUnitId,
                        amount = amount,
                        trackingNumber = tracking,
                        date = date,
                        note = note,
                        receiptImageUrl = receiptImageUrl,
                        paymentMethod = paymentMethod,
                        autoApprove = autoApprove
                    )
                } else {
                    viewModel.submitResidentPayment(
                        amount = amount,
                        trackingNumber = tracking,
                        date = date,
                        note = note,
                        receiptImageUrl = receiptImageUrl,
                        paymentMethod = paymentMethod
                    )
                }
                onStateChange(
                    state.copy(
                        showNewPaymentDialog = false,
                        preselectedPaymentUnitId = null,
                        prefillRegistrationFeePayment = false
                    )
                )
            }
        )
    }

    val allBuildingTickets by viewModel.tickets.collectAsStateWithLifecycle()
    val scheduledServices by viewModel.scheduledServices.collectAsStateWithLifecycle()

    if (state.showNewTicketDialog) {
        NewTicketDialog(
            existingOpenTickets = allBuildingTickets,
            onEndorseExistingTicket = { existing ->
                viewModel.endorseTicket(existing.id)
                onStateChange(state.copy(showNewTicketDialog = false))
            },
            onDismiss = { onStateChange(state.copy(showNewTicketDialog = false)) },
            onSubmit = { title, cat, desc, priority, attachmentUri ->
                viewModel.submitResidentTicket(title, cat, desc, priority, attachmentUri)
                onStateChange(state.copy(showNewTicketDialog = false))
            }
        )
    }

    if (state.showNewAnnouncementDialog || state.editingAnnouncement != null) {
        val editingItem = state.editingAnnouncement
        val editingMeta = editingItem?.let { announcementExtrasStore?.getExtras(it.id) }
        val modalDebtSplits = if (accountingStore != null) {
            accountingStore.debtSplits.collectAsStateWithLifecycle().value
        } else {
            emptyMap()
        }
        AnnouncementEditorDialog(
            editingAnnouncement = editingItem,
            editingExtras = editingMeta,
            units = units,
            debtSplits = modalDebtSplits,
            onDismiss = {
                onStateChange(state.copy(showNewAnnouncementDialog = false, editingAnnouncement = null))
            },
            onSubmit = { draft ->
                val bldId = building?.id.orEmpty()
                if (editingItem != null) {
                    viewModel.updateAnnouncement(
                        existing = editingItem,
                        title = draft.title,
                        content = draft.content,
                        priority = draft.priority,
                        displayRange = draft.displayRange,
                        sendInstantNotification = draft.sendInstantNotification
                    ) { updated ->
                        val nextMeta = (editingMeta ?: AnnouncementExtras(announcementId = updated.id)).copy(
                            announcementId = updated.id,
                            categoryCode = draft.categoryCode,
                            isPinned = draft.isPinned,
                            expiresAtJalali = draft.expiresAtJalali,
                            eventDateJalali = draft.eventDateJalali,
                            timeRangeSlot = draft.timeRangeSlot,
                            audienceType = draft.audienceType,
                            targetFloors = draft.targetFloors,
                            attachmentImageUri = draft.attachmentImageUri,
                            externalLink = draft.externalLink
                        )
                        announcementExtrasStore?.saveExtras(bldId, nextMeta)?.let { saved ->
                            AnnouncementExtrasCloudSync.pushExtras(context, bldId, saved)
                        }
                        if (draft.sendInstantNotification) {
                            AnnouncementNotificationHelper.showAnnouncementNotification(
                                context = context,
                                buildingName = building?.name.orEmpty(),
                                announcement = updated
                            )
                            viewModel.authPreferences.markAnnouncementNotified(
                                AnnouncementNotificationHelper.buildAnnouncementNotificationKey(updated)
                            )
                        }
                    }
                } else {
                    viewModel.publishAnnouncement(
                        title = draft.title,
                        content = draft.content,
                        priority = draft.priority,
                        displayRange = draft.displayRange,
                        sendInstantNotification = draft.sendInstantNotification
                    ) { published ->
                        val meta = AnnouncementExtras(
                            announcementId = published.id,
                            categoryCode = draft.categoryCode,
                            isPinned = draft.isPinned,
                            expiresAtJalali = draft.expiresAtJalali,
                            eventDateJalali = draft.eventDateJalali,
                            timeRangeSlot = draft.timeRangeSlot,
                            audienceType = draft.audienceType,
                            targetFloors = draft.targetFloors,
                            attachmentImageUri = draft.attachmentImageUri,
                            externalLink = draft.externalLink
                        )
                        announcementExtrasStore?.saveExtras(bldId, meta)?.let { saved ->
                            AnnouncementExtrasCloudSync.pushExtras(context, bldId, saved)
                        }
                        if (draft.sendInstantNotification) {
                            AnnouncementNotificationHelper.showAnnouncementNotification(
                                context = context,
                                buildingName = building?.name.orEmpty(),
                                announcement = published
                            )
                            viewModel.authPreferences.markAnnouncementNotified(
                                AnnouncementNotificationHelper.buildAnnouncementNotificationKey(published)
                            )
                        }
                    }
                }
                onStateChange(state.copy(showNewAnnouncementDialog = false, editingAnnouncement = null))
            }
        )
    }

    if (state.showQrInviteDialog) {
        if (building == null || building.id.isBlank()) {
            AlertDialog(
                onDismissRequest = { onStateChange(state.copy(showQrInviteDialog = false)) },
                title = { Text("اطلاعات ساختمان ثبت نشده است") },
                text = { Text("ابتدا اطلاعات ساختمان را تکمیل و ذخیره کنید تا کد QR و لینک دعوت اختصاصی صادر شود.") },
                confirmButton = {
                    Button(
                        onClick = {
                            onStateChange(state.copy(showQrInviteDialog = false))
                            viewModel.selectManagerTab(ManagerTab.BUILDING_MGMT)
                        }
                    ) {
                        Text("تنظیم اطلاعات ساختمان")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { onStateChange(state.copy(showQrInviteDialog = false)) }) {
                        Text("بستن")
                    }
                }
            )
        } else {
            val qrState by viewModel.managerQrState.collectAsStateWithLifecycle()
            val activeQrState = qrState ?: viewModel.getOrGenerateManagerQr(forceRegenerate = false)
            QrInvitationGeneratorDialog(
                building = building,
                qrState = activeQrState,
                onRegenerateQr = { validDays ->
                    viewModel.getOrGenerateManagerQr(forceRegenerate = true, validDays = validDays)
                },
                onCopyFeedback = { msg -> viewModel.showMessage(msg) },
                onDismiss = { onStateChange(state.copy(showQrInviteDialog = false)) }
            )
        }
    }

    if (state.showQrJoinDialog) {
        val defaultPayload = remember(building, state.prefillJoinInvite) {
            state.prefillJoinInvite?.takeIf { it.isNotBlank() } ?: ""
        }
        QrJoinBuildingDialog(
            defaultQrPayload = defaultPayload,
            building = building,
            activeInviteHint = building?.activeQrPayload,
            onLookupCloudInvite = viewModel::lookupCloudInviteCode,
            onDismiss = { onStateChange(state.copy(showQrJoinDialog = false, prefillJoinInvite = null)) },
            onSubmit = { qr, unitNum, name, phone ->
                viewModel.processResidentFirstLoginWithQr(qr, unitNum, name, phone)
                onStateChange(state.copy(showQrJoinDialog = false, prefillJoinInvite = null))
            }
        )
    }

    SyncAndDiagnosticsModalHost(
        state = state,
        onStateChange = onStateChange,
        viewModel = viewModel,
        buildingName = building?.name.orEmpty(),
        isManagerOnline = isManagerOnline,
        isCloudConnected = isCloudConnected,
        onConnectGoogleAccount = onConnectGoogleAccount,
        syncState = syncState,
        unsyncedRecordsCount = unsyncedRecordsCount,
        lastSyncTimestamp = lastSyncTimestamp,
        isFirestoreSyncing = isFirestoreSyncing,
        firestoreSyncSummary = firestoreSyncSummary
    )

    val technicians by viewModel.technicians.collectAsStateWithLifecycle()
    val currentTechnician by viewModel.currentTechnician.collectAsStateWithLifecycle()

    if (state.showSecurityDialog) {
        val isBioEnabled by viewModel.isBiometricEnabled.collectAsStateWithLifecycle()
        val isBioDashboardLockEnabled by viewModel.isBiometricDashboardLockEnabled.collectAsStateWithLifecycle()
        val uiAppearance by viewModel.uiAppearance.collectAsStateWithLifecycle()
        val accountName = when (currentRole) {
            UserRole.MANAGER -> accountDisplayName ?: "مدیر ساختمان (حالت محلی)"
            UserRole.RESIDENT -> currentResidentUnit?.let { unit ->
                "واحد ${unit.unitNumber} (${unit.residentName.ifBlank { accountDisplayName ?: "ساکن" }})"
            } ?: accountDisplayName ?: "ساکن"
            UserRole.TECHNICIAN -> currentTechnician?.let { "${it.fullName} • ${it.specialtiesPersianLabel()}" }
                ?: accountDisplayName ?: "تعمیرکار متخصص"
        }

        SecuritySettingsDialog(
            currentRole = currentRole,
            accountName = accountName,
            isCloudConnected = isCloudConnected,
            onConnectGoogleAccount = onConnectGoogleAccount,
            isBiometricEnabled = isBioEnabled,
            isBiometricDashboardLockEnabled = isBioDashboardLockEnabled,
            isDarkTheme = isDarkTheme,
            hasManagerPassword = viewModel.hasManagerPassword(),
            uiAppearance = uiAppearance,
            onUpdateUiAppearance = { viewModel.updateUiAppearance(it) },
            onResetUiAppearance = { viewModel.resetUiAppearance() },
            onToggleDarkTheme = { viewModel.toggleDarkTheme(it) },
            onToggleBiometrics = { viewModel.toggleBiometricSetting(it) },
            onToggleBiometricDashboardLock = { viewModel.toggleBiometricDashboardLock(it) },
            onChangePassword = { curr, newP, conf ->
                viewModel.changePasswordFromSettings(curr, newP, conf)
            },
            onLogout = {
                onStateChange(state.copy(showSecurityDialog = false))
                viewModel.logout()
            },
            onDismiss = { onStateChange(state.copy(showSecurityDialog = false)) },
            onShowMessage = { viewModel.showMessage(it) }
        )
    }

    if (state.showBiometricAuthForManagerDashboard) {
        BiometricDashboardAuthDialog(
            targetRole = UserRole.MANAGER,
            title = "ورود امن به داشبورد مدیریت ساختمان",
            subtitle = "تأیید هویت مدیر با اثر انگشت یا رمز عبور",
            onAuthenticateSuccess = {
                onStateChange(state.copy(showBiometricAuthForManagerDashboard = false))
                viewModel.recordBiometricSuccess()
                viewModel.switchRole(UserRole.MANAGER)
                viewModel.showMessage("احراز هویت مدیر با موفقیت تأیید شد.")
            },
            onVerifyPassword = { entered ->
                viewModel.verifyManagerPassword(entered)
            },
            onDismiss = {
                onStateChange(state.copy(showBiometricAuthForManagerDashboard = false))
            }
        )
    }

    if (state.showBuildingSettingsDialog) {
        BuildingSettingsDialog(
            building = building,
            chargeRule = chargeRule,
            currentPeriod = currentFinancialPeriod,
            financePolicy = activeFinancePolicy,
            initialTab = state.buildingSettingsInitialTab,
            onSaveSettings = { name, addr, totalUnits, area, phone, rules, formula, base, sqm, person, cycle ->
                viewModel.saveBuildingSettings(name, addr, totalUnits, area, phone, rules, formula, base, sqm, person, cycle)
            },
            onSaveFinancialPeriod = { name, start, end, status ->
                viewModel.saveFinancialPeriod(name, start, end, status)
            },
            onSaveFinancePolicy = if (financePolicyStore != null) {
                { updatedPolicy ->
                    val bldId = building?.id.orEmpty()
                    val saved = financePolicyStore.savePolicy(bldId, updatedPolicy)
                    CommunityAndFinanceCloudSync.pushFinancePolicy(context, bldId, saved)
                    viewModel.showMessage("اطلاعات بانکی، مهلت پرداخت و تنظیمات جریمه دیرکرد ذخیره و همگام‌سازی شد.")
                }
            } else null,
            onDismiss = { onStateChange(state.copy(showBuildingSettingsDialog = false, buildingSettingsInitialTab = 0)) }
        )
    }

    if (state.showVisitorManagementDialog) {
        VisitorManagementDialog(
            visitorLogs = visitorLogs,
            cachedResidents = cachedResidents,
            units = units,
            onDismiss = { onStateChange(state.copy(showVisitorManagementDialog = false)) },
            onLogVisitorEntry = { unitNumber, visitorName, phone, plate, purpose, hostName, notes ->
                viewModel.logVisitorEntry(
                    unitNumber = unitNumber,
                    visitorName = visitorName,
                    visitorPhone = phone,
                    vehiclePlate = plate,
                    visitPurpose = purpose,
                    hostResidentName = hostName,
                    notes = notes
                )
            },
            onRecordVisitorExit = { logId ->
                viewModel.recordVisitorExit(logId)
            },
            onSaveResidentInfo = { unitNum, name, phone, natId, emContact, plate, resType, occ ->
                viewModel.saveResidentInfo(
                    unitNumber = unitNum,
                    fullName = name,
                    phone = phone,
                    nationalId = natId,
                    emergencyContact = emContact,
                    vehiclePlate = plate,
                    residencyType = resType,
                    occupants = occ
                )
            },
            onGenerateVisitorQrClick = { onStateChange(state.copy(showVisitorPassQrDialog = true)) }
        )
    }

    if (state.showVisitorPassQrDialog) {
        VisitorPassQrDialog(
            currentUnit = currentResidentUnit,
            allUnits = units,
            buildingName = building?.name.orEmpty(),
            buildingId = building?.id.orEmpty(),
            onDismiss = { onStateChange(state.copy(showVisitorPassQrDialog = false)) },
            onGeneratePass = { unitNum, name, phone, plate, purpose, hours, notes, onGenerated ->
                viewModel.generateVisitorAccessPass(
                    unitNumber = unitNum,
                    visitorName = name,
                    visitorPhone = phone,
                    vehiclePlate = plate,
                    visitPurpose = purpose,
                    validHours = hours,
                    notes = notes,
                    onPassGenerated = onGenerated
                )
            }
        )
    }

    state.reviewingPayment?.let { payment ->
        ReviewPaymentDialog(
            payment = payment,
            onDismiss = { onStateChange(state.copy(reviewingPayment = null)) },
            onApprove = { note ->
                viewModel.approvePayment(payment.id, note.takeIf { it.isNotBlank() })
                onStateChange(state.copy(reviewingPayment = null))
            },
            onReject = { reason ->
                viewModel.rejectPayment(payment.id, reason)
                onStateChange(state.copy(reviewingPayment = null))
            }
        )
    }

    state.reviewingTicket?.let { ticket ->
        ReviewTicketDialog(
            ticket = ticket,
            onDismiss = { onStateChange(state.copy(reviewingTicket = null)) },
            onSubmitResponse = { status, response ->
                viewModel.respondToTicket(ticket.id, status, response)
                onStateChange(state.copy(reviewingTicket = null))
            }
        )
    }

    if (state.showManagerAccessScanner) {
        ManagerAccessScannerDialog(
            building = building,
            units = units,
            relay = viewModel.relay,
            onDismiss = { onStateChange(state.copy(showManagerAccessScanner = false)) },
            onLogResidentEntry = { unitNumber, residentName ->
                viewModel.logResidentArrival(unitNumber, residentName)
            },
            onLogVisitorEntry = { unitNumber, visitorName, passCode ->
                viewModel.logVisitorArrivalFromQr(unitNumber, visitorName, passCode)
            }
        )
    }

    if (state.showResidentPersonalQrDialog && currentResidentUnit != null) {
        ResidentAccessQrDialog(
            currentUnit = currentResidentUnit,
            building = building,
            relay = viewModel.relay,
            onDismiss = { onStateChange(state.copy(showResidentPersonalQrDialog = false)) },
            onRegenerateQr = { unit, onComplete ->
                viewModel.regenerateResidentQr(unit, onComplete)
            }
        )
    }

    val liveRepairOrders by viewModel.repairOrders.collectAsStateWithLifecycle()

    RepairModalDialogsHost(
        state = state,
        onStateChange = onStateChange,
        viewModel = viewModel,
        currentRole = currentRole,
        units = units,
        currentResidentUnit = currentResidentUnit,
        technicians = technicians,
        liveRepairOrders = liveRepairOrders
    )

    if (state.showBulkAddUnitsDialog) {
        val existingNumbers = remember(units) { units.map { it.unitNumber }.toSet() }
        val activeBuildingId = building?.id.orEmpty()
        BulkAddUnitsDialog(
            existingUnitNumbers = existingNumbers,
            defaultFloors = (building?.totalFloors ?: 5).coerceIn(1, 30),
            onDismiss = { onStateChange(state.copy(showBulkAddUnitsDialog = false)) },
            onConfirm = { specs ->
                onStateChange(state.copy(showBulkAddUnitsDialog = false))
                viewModel.addBuildingUnitsBatch(specs) { createdUnit, spec ->
                    if (accountingStore != null && spec.parkingCount > 0) {
                        val bldId = createdUnit.buildingId.ifBlank { activeBuildingId }
                        val saved = accountingStore.saveDebtSplit(
                            bldId,
                            com.example.data.repository.UnitDebtSplit(
                                unitId = createdUnit.id,
                                occupancyType = com.example.data.repository.UnitDebtSplit.OCCUPANCY_VACANT,
                                parkingCount = spec.parkingCount,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                        OperationsAndAccountingCloudSync.pushDebtSplit(context, bldId, saved)
                    }
                }
            }
        )
    }

    if (state.showResidentProfileRequestDialog && currentResidentUnit != null && communityHubStore != null) {
        val bldId = building?.id.orEmpty()
        ResidentProfileUpdateRequestDialog(
            unit = currentResidentUnit,
            onDismiss = { onStateChange(state.copy(showResidentProfileRequestDialog = false)) },
            onSubmitRequest = { body ->
                onStateChange(state.copy(showResidentProfileRequestDialog = false))
                communityHubStore.sendMessage(
                    buildingId = bldId,
                    unitId = currentResidentUnit.id,
                    unitNumber = currentResidentUnit.unitNumber,
                    residentName = currentResidentUnit.residentName,
                    senderRole = "RESIDENT",
                    body = body
                )?.let { sent ->
                    CommunityAndFinanceCloudSync.pushDirectMessage(context, bldId, sent)
                }
                viewModel.showMessage("درخواست به‌روزرسانی مشخصات شما برای مدیر ساختمان ارسال شد.")
            }
        )
    }

    state.editingUnit?.let { targetUnit ->
        val existingSplit = remember(targetUnit.id, accountingStore) {
            accountingStore?.getDebtSplit(building?.id.orEmpty(), targetUnit.id)
        }
        val existingNumbers = remember(units) { units.map { it.unitNumber }.toSet() }
        EditUnitDialog(
            unit = targetUnit,
            existingSplit = existingSplit,
            existingUnitNumbers = existingNumbers,
            calculatePreviewCharge = { area, persons ->
                viewModel.calculatePreviewMonthlyCharge(area, persons)
            },
            formatCurrency = { viewModel.formatCurrency(it) },
            onDismiss = { onStateChange(state.copy(editingUnit = null)) },
            onSave = { updated ->
                viewModel.updateUnitDetails(updated)
                onStateChange(state.copy(editingUnit = null))
            },
            onSaveAdvanced = { updatedUnit, updatedSplit ->
                viewModel.updateUnitDetails(updatedUnit)
                if (accountingStore != null) {
                    val bldId = updatedUnit.buildingId.ifBlank { building?.id.orEmpty() }
                    val saved = accountingStore.saveDebtSplit(bldId, updatedSplit)
                    OperationsAndAccountingCloudSync.pushDebtSplit(context, bldId, saved)
                }
                onStateChange(state.copy(editingUnit = null))
            },
            onDelete = { deleted ->
                viewModel.deleteUnit(deleted)
                onStateChange(state.copy(editingUnit = null))
            },
            onResetLocalPassword = { target ->
                viewModel.resetUnitLocalPassword(target)
            }
        )
    }

    val liveTechReviews = if (maintenanceEnhancementsStore != null) {
        maintenanceEnhancementsStore.reviews.collectAsStateWithLifecycle().value
    } else {
        emptyList()
    }
    val liveTechResumes = if (maintenanceEnhancementsStore != null) {
        maintenanceEnhancementsStore.resumes.collectAsStateWithLifecycle().value
    } else {
        emptyMap()
    }
    TechnicianModalDialogsHost(
        state = state,
        onStateChange = onStateChange,
        viewModel = viewModel,
        technicians = technicians,
        technicianReviews = liveTechReviews
    )

    ScheduledServiceModalDialogsHost(
        state = state,
        onStateChange = onStateChange,
        viewModel = viewModel,
        existingServices = scheduledServices
    )

    ServiceOfferModalDialogsHost(
        state = state,
        onStateChange = onStateChange,
        viewModel = viewModel,
        currentRole = currentRole,
        currentTechnician = currentTechnician,
        units = units,
        currentResidentUnit = currentResidentUnit
    )

    AiAssistantModalHost(
        state = state,
        onStateChange = onStateChange,
        viewModel = viewModel,
        currentRole = currentRole,
        building = building,
        currentResidentUnit = currentResidentUnit,
        units = units,
        tickets = allBuildingTickets,
        repairOrders = liveRepairOrders
    )

    if (state.showFinancePolicyDialog && financePolicyStore != null) {
        BuildingFinancePolicyDialog(
            currentPolicy = activeFinancePolicy,
            onDismiss = { onStateChange(state.copy(showFinancePolicyDialog = false)) },
            onSave = { updatedPolicy ->
                val bldId = building?.id.orEmpty()
                val saved = financePolicyStore.savePolicy(bldId, updatedPolicy)
                CommunityAndFinanceCloudSync.pushFinancePolicy(context, bldId, saved)
                onStateChange(state.copy(showFinancePolicyDialog = false))
                viewModel.showMessage("اطلاعات بانکی، مهلت پرداخت و تنظیمات جریمه دیرکرد ذخیره و همگام‌سازی شد.")
            },
            onOpenDataGovernance = if (dataGovernanceStore != null && currentRole == UserRole.MANAGER) {
                {
                    onStateChange(
                        state.copy(
                            showFinancePolicyDialog = false,
                            showDataGovernancePolicyDialog = true
                        )
                    )
                }
            } else null
        )
    }

    if (state.showDataGovernancePolicyDialog && dataGovernanceStore != null && currentRole == UserRole.MANAGER) {
        DataGovernancePolicyDialog(
            currentPolicy = activeGovernancePolicy,
            units = units,
            entitlements = activeEntitlements,
            onDismiss = { onStateChange(state.copy(showDataGovernancePolicyDialog = false)) },
            onSavePolicy = { updated ->
                val bldId = building?.id.orEmpty()
                val saved = dataGovernanceStore.savePolicy(bldId, updated)
                DataGovernanceCloudSync.pushPolicy(context, bldId, saved)
                viewModel.recordGovernanceAuditEvent(
                    actionType = "DATA_POLICY_UPDATED",
                    description = "به‌روزرسانی سیاست‌های حاکمیت داده و قفل تماس/تخفیف",
                    details = "ثبت‌نام: ${saved.registrationFeeAmount} تومان | قفل سفارش فعال: ${saved.requireActiveOrderForTechPhone} | مخفی‌سازی سایر واحدها: ${saved.hideOtherUnitsPiiFromResidents}"
                )
                onStateChange(state.copy(showDataGovernancePolicyDialog = false))
                viewModel.showMessage("سیاست‌های دسترسی و حریم خصوصی ذخیره و همگام‌سازی شد.")
            },
            onToggleUnitEntitlement = { unit, paid ->
                val bldId = building?.id.orEmpty()
                val updated = dataGovernanceStore.setEntitlement(
                    buildingId = bldId,
                    unitId = unit.id,
                    registrationFeePaid = paid,
                    approvedBy = "مدیر ساختمان"
                )
                DataGovernanceCloudSync.pushEntitlement(context, bldId, updated)
                viewModel.recordGovernanceAuditEvent(
                    actionType = if (paid) "ENTITLEMENT_APPROVED" else "ENTITLEMENT_REVOKED",
                    description = if (paid) "تأیید دستی دسترسی ثبت‌نام واحد ${unit.unitNumber}" else "لغو دسترسی ثبت‌نام واحد ${unit.unitNumber}",
                    details = "واحد: ${unit.residentName}"
                )
                viewModel.showMessage(
                    if (paid) "دسترسی واحد ${unit.unitNumber} بازگشایی شد."
                    else "دسترسی واحد ${unit.unitNumber} مجدداً محدود شد."
                )
            },
            onBulkApproveExistingUnits = {
                val bldId = building?.id.orEmpty()
                val approved = dataGovernanceStore.bulkApproveUnits(
                    buildingId = bldId,
                    unitIds = units.map { it.id },
                    approvedBy = "مدیر ساختمان"
                )
                approved.forEach { DataGovernanceCloudSync.pushEntitlement(context, bldId, it) }
                viewModel.recordGovernanceAuditEvent(
                    actionType = "ENTITLEMENT_BULK_APPROVED",
                    description = "تأیید دسته‌ای دسترسی ${approved.size} واحد فعال قبلی",
                    details = "مهاجرت ایمن واحدهای موجود"
                )
                viewModel.showMessage("دسترسی ${PersianDateUtil.formatInt(approved.size)} واحد فعال تأیید شد.")
            }
        )
    }

    state.pendingUnlockEvaluation?.let { eval ->
        val feePaid = LocalDataGovernanceContext.current.isRegistrationFeePaid()
        DataAccessUnlockDialog(
            evaluation = eval,
            registrationFeeAmount = activeGovernancePolicy.registrationFeeAmount,
            isRegistrationFeePaid = feePaid,
            subjectTitle = state.pendingUnlockSubject,
            onDismiss = {
                onStateChange(state.copy(pendingUnlockEvaluation = null, pendingUnlockSubject = ""))
            },
            onPayRegistrationFee = {
                onStateChange(
                    state.copy(
                        pendingUnlockEvaluation = null,
                        pendingUnlockSubject = "",
                        viewingTechnicianProfile = null,
                        activeResidentRepairOrder = null,
                        showEmergencyContactsDialog = false,
                        showNewPaymentDialog = true,
                        prefillRegistrationFeePayment = true
                    )
                )
            },
            onCreateRepairOrder = {
                onStateChange(
                    state.copy(
                        pendingUnlockEvaluation = null,
                        pendingUnlockSubject = "",
                        viewingTechnicianProfile = null,
                        showEmergencyContactsDialog = false,
                        showCreateRepairOrderDialog = true
                    )
                )
            }
        )
    }

    state.activeChatOrder?.let { selectedChatOrder ->
        if (orderChatStore != null) {
            val liveOrder = liveRepairOrders.find { it.id == selectedChatOrder.id } ?: selectedChatOrder
            val allChatMsgs by orderChatStore.messagesFlow.collectAsStateWithLifecycle()
            val orderMsgs = remember(allChatMsgs, liveOrder.id) {
                allChatMsgs.filter { it.orderId == liveOrder.id }.sortedBy { it.timestamp }
            }
            val senderName = when (currentRole) {
                UserRole.MANAGER -> accountDisplayName?.takeIf { it.isNotBlank() } ?: "مدیر ساختمان"
                UserRole.TECHNICIAN -> currentTechnician?.fullName?.takeIf { it.isNotBlank() } ?: "تکنسین اعزامی"
                UserRole.RESIDENT -> currentResidentUnit?.residentName?.takeIf { it.isNotBlank() }
                    ?: "واحد ${PersianDateUtil.formatInt(currentResidentUnit?.unitNumber ?: liveOrder.unitNumber)}"
            }
            val bldId = building?.id.orEmpty()
            val latestMsgTs = orderMsgs.maxOfOrNull { it.timestamp } ?: System.currentTimeMillis()
            LaunchedEffect(bldId, liveOrder.id, orderMsgs.size, currentRole) {
                orderChatStore.markOrderRead(
                    buildingId = bldId,
                    orderId = liveOrder.id,
                    role = currentRole.name,
                    upToTimestamp = latestMsgTs
                )
            }
            OrderChatDialog(
                order = liveOrder,
                currentRole = currentRole,
                currentUserName = senderName,
                messages = orderMsgs,
                onSendMessage = { rawBody ->
                    val sent = orderChatStore.sendMessage(
                        buildingId = bldId,
                        orderId = liveOrder.id,
                        senderRole = currentRole.name,
                        senderName = senderName,
                        rawBody = rawBody
                    )
                    if (sent != null) {
                        OrderChatCloudSync.pushOrderMessage(
                            context = context,
                            buildingId = bldId,
                            message = sent,
                            unitId = liveOrder.unitId
                        )
                    }
                },
                onDismiss = { onStateChange(state.copy(activeChatOrder = null)) }
            )
        }
    }

    if (state.showNewPollDialog && communityHubStore != null) {
        NewPollDialog(
            onDismiss = { onStateChange(state.copy(showNewPollDialog = false)) },
            onSubmit = { title, description, options, deadline ->
                val bldId = building?.id.orEmpty()
                val created = communityHubStore.createPoll(
                    buildingId = bldId,
                    title = title,
                    description = description,
                    optionLabels = options,
                    deadlineDate = deadline
                )
                CommunityAndFinanceCloudSync.pushPoll(context, bldId, created)
                onStateChange(state.copy(showNewPollDialog = false))
                viewModel.showMessage("نظرسنجی «$title» برای ساکنان منتشر شد.")
            }
        )
    }

    if (state.showShareFinanceReportDialog) {
        val expenses by viewModel.expenses.collectAsStateWithLifecycle()
        val payments by viewModel.payments.collectAsStateWithLifecycle()
        val buildingTitle = building?.name?.ifBlank { "مجتمع مسکونی" } ?: "مجتمع مسکونی"
        val monthlyExpectedCharge = remember(units, building, chargeRule) {
            units.sumOf { viewModel.calculateMonthlyChargeAmount(it).coerceAtLeast(0L) }
        }
        val initialRange = state.reportInitialRange ?: ShamsiDateRange.forPreset(ShamsiRangePreset.ALL)
        AdvancedFinanceExportDialog(
            initialRange = initialRange,
            expenses = expenses,
            payments = payments,
            units = units,
            monthlyExpectedChargeTotal = monthlyExpectedCharge,
            formatCurrency = { viewModel.formatCurrency(it) },
            onExportPdf = { selectedRange, options ->
                onStateChange(state.copy(showShareFinanceReportDialog = false, reportInitialRange = null))
                runCatching {
                    val filteredExp = FinancialRangeAnalytics.filterExpenses(expenses, selectedRange)
                    val filteredPay = FinancialRangeAnalytics.filterPayments(payments, selectedRange)
                    val metrics = FinancialRangeAnalytics.computeMetrics(
                        expenses, payments, units, selectedRange, monthlyExpectedCharge
                    )
                    val buckets = FinancialRangeAnalytics.buildComparativeBuckets(
                        expenses, payments, selectedRange, monthlyExpectedCharge
                    )
                    val catComparisons = FinancialRangeAnalytics.buildCategoryComparisons(expenses, selectedRange)
                    val unitRows = FinancialRangeAnalytics.buildUnitRangeRows(
                        units, filteredPay, { viewModel.calculateMonthlyChargeAmount(it) }, metrics.monthsCovered
                    )
                    val file = AdvancedFinancialReportExporter.exportAdvancedPdfFile(
                        context = context,
                        building = building,
                        range = selectedRange,
                        metrics = metrics,
                        buckets = buckets,
                        categoryComparisons = catComparisons,
                        expenses = filteredExp,
                        payments = filteredPay,
                        unitRows = unitRows,
                        policy = activeFinancePolicy,
                        formatCurrency = { viewModel.formatCurrency(it) },
                        options = options
                    )
                    val shared = FinancialReportExporter.shareFile(
                        context = context,
                        file = file,
                        mimeType = "application/pdf",
                        chooserTitle = "ارسال گزارش تحلیلی PDF"
                    )
                    if (!shared) viewModel.showMessage("امکان اشتراک‌گذاری فایل PDF وجود ندارد.")
                }.onFailure {
                    viewModel.showMessage("خطا در تولید فایل PDF گزارش تحلیلی.")
                }
            },
            onExportCsv = { selectedRange, options ->
                onStateChange(state.copy(showShareFinanceReportDialog = false, reportInitialRange = null))
                runCatching {
                    val filteredExp = FinancialRangeAnalytics.filterExpenses(expenses, selectedRange)
                    val filteredPay = FinancialRangeAnalytics.filterPayments(payments, selectedRange)
                    val metrics = FinancialRangeAnalytics.computeMetrics(
                        expenses, payments, units, selectedRange, monthlyExpectedCharge
                    )
                    val buckets = FinancialRangeAnalytics.buildComparativeBuckets(
                        expenses, payments, selectedRange, monthlyExpectedCharge
                    )
                    val catComparisons = FinancialRangeAnalytics.buildCategoryComparisons(expenses, selectedRange)
                    val unitRows = FinancialRangeAnalytics.buildUnitRangeRows(
                        units, filteredPay, { viewModel.calculateMonthlyChargeAmount(it) }, metrics.monthsCovered
                    )
                    val file = AdvancedFinancialReportExporter.exportAdvancedCsvFile(
                        context = context,
                        buildingName = buildingTitle,
                        range = selectedRange,
                        metrics = metrics,
                        buckets = buckets,
                        categoryComparisons = catComparisons,
                        expenses = filteredExp,
                        payments = filteredPay,
                        unitRows = unitRows,
                        options = options
                    )
                    val shared = FinancialReportExporter.shareFile(
                        context = context,
                        file = file,
                        mimeType = "text/csv",
                        chooserTitle = "ارسال گزارش اکسل (CSV) تحلیلی"
                    )
                    if (!shared) viewModel.showMessage("امکان اشتراک‌گذاری فایل CSV وجود ندارد.")
                }.onFailure {
                    viewModel.showMessage("خطا در تولید فایل CSV گزارش تحلیلی.")
                }
            },
            onShareText = { selectedRange, _ ->
                onStateChange(state.copy(showShareFinanceReportDialog = false, reportInitialRange = null))
                val metrics = FinancialRangeAnalytics.computeMetrics(
                    expenses, payments, units, selectedRange, monthlyExpectedCharge
                )
                val catComparisons = FinancialRangeAnalytics.buildCategoryComparisons(expenses, selectedRange)
                val reportText = AdvancedFinancialReportExporter.buildAdvancedTextSummary(
                    building = building,
                    currentPeriod = currentFinancialPeriod,
                    range = selectedRange,
                    metrics = metrics,
                    categoryComparisons = catComparisons,
                    policy = activeFinancePolicy,
                    formatCurrency = { viewModel.formatCurrency(it) }
                )
                FinancialReportExporter.sharePlainText(
                    context = context,
                    text = reportText,
                    chooserTitle = "اشتراک‌گذاری گزارش تحلیلی مالی"
                )
            },
            onDismiss = { onStateChange(state.copy(showShareFinanceReportDialog = false, reportInitialRange = null)) }
        )
    }

    state.statementUnit?.let { unit ->
        val payments by viewModel.payments.collectAsStateWithLifecycle()
        val unitPayments = remember(payments, unit.id) { payments.filter { it.unitId == unit.id } }
        val debtSplits = if (accountingStore != null) {
            accountingStore.debtSplits.collectAsStateWithLifecycle().value
        } else {
            emptyMap()
        }
        val monthlyCharge = remember(unit, building, chargeRule) {
            viewModel.calculateMonthlyChargeAmount(unit)
        }
        UnitStatementDialog(
            unit = unit,
            monthlyChargeAmount = monthlyCharge,
            debtSplit = debtSplits[unit.id],
            payments = unitPayments,
            policy = activeFinancePolicy,
            formatCurrency = { viewModel.formatCurrency(it) },
            isManagerMode = currentRole == UserRole.MANAGER,
            onEditDebtSplit = if (currentRole == UserRole.MANAGER && accountingStore != null) {
                { onStateChange(state.copy(statementUnit = null, debtSplitUnit = unit)) }
            } else null,
            onExportPdf = {
                runCatching {
                    val file = UnitStatementExporter.exportStatementPdfFile(
                        context = context,
                        buildingName = building?.name.orEmpty(),
                        unit = unit,
                        monthlyChargeAmount = monthlyCharge,
                        debtSplit = debtSplits[unit.id],
                        payments = unitPayments,
                        policy = activeFinancePolicy,
                        formatCurrency = { viewModel.formatCurrency(it) }
                    )
                    val shared = FinancialReportExporter.shareFile(
                        context = context,
                        file = file,
                        mimeType = "application/pdf",
                        chooserTitle = "ارسال صورت‌حساب PDF واحد ${unit.unitNumber}"
                    )
                    if (!shared) viewModel.showMessage("امکان اشتراک‌گذاری فایل PDF وجود ندارد.")
                }.onFailure {
                    viewModel.showMessage("خطا در تولید صورت‌حساب PDF واحد.")
                }
            },
            onShareText = {
                val text = UnitStatementExporter.buildStatementText(
                    buildingName = building?.name.orEmpty(),
                    unit = unit,
                    monthlyChargeAmount = monthlyCharge,
                    debtSplit = debtSplits[unit.id],
                    payments = unitPayments,
                    policy = activeFinancePolicy,
                    formatCurrency = { viewModel.formatCurrency(it) }
                )
                FinancialReportExporter.sharePlainText(
                    context = context,
                    text = text,
                    chooserTitle = "اشتراک‌گذاری صورت‌حساب واحد ${unit.unitNumber}"
                )
            },
            onExportPdfForPeriod = { period ->
                val filteredPayments = UnitStatementExporter.filterPayments(unitPayments, period)
                runCatching {
                    val file = UnitStatementExporter.exportStatementPdfFile(
                        context = context,
                        buildingName = building?.name.orEmpty(),
                        unit = unit,
                        monthlyChargeAmount = monthlyCharge,
                        debtSplit = debtSplits[unit.id],
                        payments = filteredPayments,
                        policy = activeFinancePolicy,
                        formatCurrency = { viewModel.formatCurrency(it) },
                        periodLabel = period.labelFa
                    )
                    val shared = FinancialReportExporter.shareFile(
                        context = context,
                        file = file,
                        mimeType = "application/pdf",
                        chooserTitle = "ارسال صورت‌حساب PDF واحد ${unit.unitNumber} (${period.labelFa})"
                    )
                    if (!shared) viewModel.showMessage("امکان اشتراک‌گذاری فایل PDF وجود ندارد.")
                }.onFailure {
                    viewModel.showMessage("خطا در تولید صورت‌حساب PDF واحد.")
                }
            },
            onShareTextForPeriod = { period ->
                val filteredPayments = UnitStatementExporter.filterPayments(unitPayments, period)
                val text = UnitStatementExporter.buildStatementText(
                    buildingName = building?.name.orEmpty(),
                    unit = unit,
                    monthlyChargeAmount = monthlyCharge,
                    debtSplit = debtSplits[unit.id],
                    payments = filteredPayments,
                    policy = activeFinancePolicy,
                    formatCurrency = { viewModel.formatCurrency(it) },
                    periodLabel = period.labelFa
                )
                FinancialReportExporter.sharePlainText(
                    context = context,
                    text = text,
                    chooserTitle = "اشتراک‌گذاری صورت‌حساب واحد ${unit.unitNumber} (${period.labelFa})"
                )
            },
            onDismiss = { onStateChange(state.copy(statementUnit = null)) }
        )
    }

    state.debtSplitUnit?.let { unit ->
        if (accountingStore != null) {
            val debtSplits by accountingStore.debtSplits.collectAsStateWithLifecycle()
            UnitDebtSplitDialog(
                unit = unit,
                existingSplit = debtSplits[unit.id],
                formatCurrency = { viewModel.formatCurrency(it) },
                onSave = { split ->
                    val bldId = building?.id.orEmpty()
                    val saved = accountingStore.saveDebtSplit(bldId, split)
                    OperationsAndAccountingCloudSync.pushDebtSplit(context, bldId, saved)
                    onStateChange(state.copy(debtSplitUnit = null))
                    viewModel.showMessage("تفکیک بدهی مالک و مستاجر برای واحد ${PersianDateUtil.formatInt(unit.unitNumber)} ذخیره و همگام‌سازی شد.")
                },
                onDismiss = { onStateChange(state.copy(debtSplitUnit = null)) }
            )
        }
    }

    if (state.showRecurringExpensesDialog && accountingStore != null) {
        val templates by accountingStore.templates.collectAsStateWithLifecycle()
        RecurringExpensesDialog(
            templates = templates,
            formatCurrency = { viewModel.formatCurrency(it) },
            onAddTemplate = { title, category, amount, vendor, note ->
                val bldId = building?.id.orEmpty()
                val created = accountingStore.addTemplate(bldId, title, category, amount, vendor, note)
                if (created != null) {
                    OperationsAndAccountingCloudSync.pushRecurringTemplate(context, bldId, created)
                }
                viewModel.showMessage("الگوی هزینه ثابت «$title» اضافه شد.")
            },
            onIssueTemplate = { tpl ->
                val bldId = building?.id.orEmpty()
                val today = PersianDateUtil.todayJalali()
                viewModel.addExpense(
                    title = tpl.title,
                    category = tpl.category,
                    amount = tpl.defaultAmount,
                    date = today,
                    description = tpl.note.ifBlank { "ثبت‌شده از الگوی هزینه ثابت ماهانه" },
                    vendor = tpl.vendorName,
                    receiptNo = ""
                )
                accountingStore.markTemplateIssued(bldId, tpl.id)?.let { issued ->
                    OperationsAndAccountingCloudSync.pushRecurringTemplate(context, bldId, issued)
                }
                viewModel.showMessage("هزینه ماهانه «${tpl.title}» ثبت شد.")
            },
            onDeleteTemplate = { tplId ->
                val bldId = building?.id.orEmpty()
                accountingStore.deleteTemplate(bldId, tplId)
                OperationsAndAccountingCloudSync.deleteRemoteRecurringTemplate(context, bldId, tplId)
                viewModel.showMessage("الگو حذف شد.")
            },
            onDismiss = { onStateChange(state.copy(showRecurringExpensesDialog = false)) }
        )
    }

    if (state.showEmergencyContactsDialog && operationsStore != null) {
        val contacts by operationsStore.contacts.collectAsStateWithLifecycle()
        EmergencyContactsDialog(
            contacts = contacts,
            isManager = currentRole == UserRole.MANAGER,
            onAddContact = { title, category, phone, note ->
                val bldId = building?.id.orEmpty()
                val added = operationsStore.addCustomContact(bldId, title, category, phone, note)
                if (added != null) {
                    OperationsAndAccountingCloudSync.pushEmergencyContact(context, bldId, added)
                }
                viewModel.showMessage("شماره «$title» به دفترچه ساختمان اضافه شد.")
            },
            onDeleteContact = { contactId ->
                val bldId = building?.id.orEmpty()
                operationsStore.deleteCustomContact(bldId, contactId)
                OperationsAndAccountingCloudSync.deleteRemoteEmergencyContact(context, bldId, contactId)
                viewModel.showMessage("شماره حذف شد.")
            },
            onDismiss = { onStateChange(state.copy(showEmergencyContactsDialog = false)) }
        )
    }

    state.handoverUnit?.let { unit ->
        if (operationsStore != null) {
            val initialRecord = remember(unit.id, building?.id) {
                operationsStore.getHandover(building?.id.orEmpty(), unit.id)
            }
            UnitHandoverChecklistDialog(
                unit = unit,
                initialRecord = initialRecord,
                onSave = { rec ->
                    val bldId = building?.id.orEmpty()
                    val saved = operationsStore.saveHandover(bldId, rec)
                    OperationsAndAccountingCloudSync.pushHandoverRecord(context, bldId, saved)
                    onStateChange(state.copy(handoverUnit = null))
                    viewModel.showMessage("چک‌لیست تحویل واحد ${PersianDateUtil.formatInt(unit.unitNumber)} ذخیره و همگام‌سازی شد.")
                },
                onShareText = { rec ->
                    val summary = operationsStore.buildHandoverSummaryText(unit.unitNumber, unit.residentName, rec)
                    FinancialReportExporter.sharePlainText(
                        context = context,
                        text = summary,
                        chooserTitle = "اشتراک صورت‌جلسه تحویل واحد ${unit.unitNumber}"
                    )
                },
                onDismiss = { onStateChange(state.copy(handoverUnit = null)) }
            )
        }
    }

    if (state.showReserveFundDialog && accountingStore != null) {
        val currentReserve by accountingStore.reserveFund.collectAsStateWithLifecycle()
        ReserveFundSettingsDialog(
            initial = currentReserve,
            onSave = { updated ->
                val bldId = building?.id.orEmpty()
                val saved = accountingStore.saveReserveFund(bldId, updated)
                OperationsAndAccountingCloudSync.pushReserveFund(context, bldId, saved)
                onStateChange(state.copy(showReserveFundDialog = false))
                viewModel.showMessage("تنظیمات صندوق جاری و عمرانی ذخیره و همگام‌سازی شد.")
            },
            onDismiss = { onStateChange(state.copy(showReserveFundDialog = false)) }
        )
    }

    if (state.showDocumentsArchiveDialog && operationsStore != null) {
        val documents by operationsStore.documents.collectAsStateWithLifecycle()
        BuildingDocumentsArchiveDialog(
            documents = documents,
            isManager = currentRole == UserRole.MANAGER,
            onSaveDocument = { title, category, dateJalali, summary, content, isPinned, existingId ->
                val bldId = building?.id.orEmpty()
                val saved = operationsStore.addOrUpdateDocument(
                    buildingId = bldId,
                    title = title,
                    category = category,
                    dateJalali = dateJalali,
                    summary = summary,
                    content = content,
                    isPinned = isPinned,
                    existingId = existingId
                )
                if (saved != null) {
                    OperationsAndAccountingCloudSync.pushDocument(context, bldId, saved)
                    viewModel.showMessage("سند «${saved.title}» در آرشیو ساختمان ذخیره شد.")
                }
            },
            onDeleteDocument = { docId ->
                val bldId = building?.id.orEmpty()
                operationsStore.deleteDocument(bldId, docId)
                OperationsAndAccountingCloudSync.deleteRemoteDocument(context, bldId, docId)
                viewModel.showMessage("سند از آرشیو حذف شد.")
            },
            onShareDocument = { doc ->
                val shareText = operationsStore.buildDocumentShareText(building?.name.orEmpty(), doc)
                FinancialReportExporter.sharePlainText(
                    context = context,
                    text = shareText,
                    chooserTitle = "اشتراک‌گذاری ${doc.title}"
                )
            },
            onDismiss = { onStateChange(state.copy(showDocumentsArchiveDialog = false)) }
        )
    }

    if (overdueReminderStore != null &&
        (state.showOverdueReminderSettingsDialog || state.showOverdueReminderDispatchDialog || state.showOverdueReminderHistoryDialog)
    ) {
        val bldId = building?.id.orEmpty()
        val bldName = building?.name.orEmpty()
        val reminderRule by overdueReminderStore.rule.collectAsStateWithLifecycle()
        val reminderLogs by overdueReminderStore.logs.collectAsStateWithLifecycle()
        val allExpenses by viewModel.expenses.collectAsStateWithLifecycle()
        val debtSplitsMap = if (accountingStore != null) {
            accountingStore.debtSplits.collectAsStateWithLifecycle().value
        } else {
            emptyMap()
        }
        val candidates = remember(bldId, bldName, units, allExpenses, activeFinancePolicy, reminderRule, debtSplitsMap, reminderLogs) {
            OverdueReminderEngine.evaluateCandidates(
                buildingId = bldId,
                buildingName = bldName,
                units = units,
                expenses = allExpenses,
                policy = activeFinancePolicy,
                rule = reminderRule,
                debtSplits = debtSplitsMap,
                store = overdueReminderStore,
                formatCurrency = { viewModel.formatCurrency(it) }
            )
        }

        if (state.showOverdueReminderSettingsDialog) {
            OverdueReminderSettingsDialog(
                initialRule = reminderRule,
                buildingName = bldName,
                policy = activeFinancePolicy,
                sampleUnit = units.firstOrNull { it.currentDebt > 0L } ?: units.firstOrNull(),
                recentExpenses = allExpenses,
                totalUnitsCount = units.size.coerceAtLeast(1),
                formatCurrency = { viewModel.formatCurrency(it) },
                onSave = { updated ->
                    overdueReminderStore.saveRule(bldId, updated)
                    onStateChange(state.copy(showOverdueReminderSettingsDialog = false))
                    viewModel.showMessage("تنظیمات یادآور خودکار معوقی‌ها ذخیره شد.")
                },
                onDismiss = { onStateChange(state.copy(showOverdueReminderSettingsDialog = false)) }
            )
        }

        if (state.showOverdueReminderDispatchDialog) {
            OverdueReminderDispatchDialog(
                candidates = candidates,
                formatCurrency = { viewModel.formatCurrency(it) },
                onDispatchInApp = { selected ->
                    val res = OverdueReminderEngine.dispatchReminders(
                        context = context,
                        buildingId = bldId,
                        buildingName = bldName,
                        candidates = selected,
                        rule = reminderRule,
                        triggerType = ReminderTriggerType.MANUAL,
                        store = overdueReminderStore,
                        communityHubStore = communityHubStore,
                        respectCooldown = false,
                        onDirectMessageSent = { msg ->
                            CommunityAndFinanceCloudSync.pushDirectMessage(context, bldId, msg)
                        },
                        formatCurrency = { viewModel.formatCurrency(it) }
                    )
                    onStateChange(state.copy(showOverdueReminderDispatchDialog = false))
                    viewModel.showMessage(res.summaryMessage)
                },
                onSendSingleSms = { cand ->
                    val opened = OverdueReminderEngine.openSmsForCandidate(
                        context = context,
                        buildingId = bldId,
                        candidate = cand,
                        store = overdueReminderStore
                    )
                    if (opened) {
                        viewModel.showMessage("اپلیکیشن پیامک برای واحد ${PersianDateUtil.formatInt(cand.unit.unitNumber)} باز شد.")
                    } else {
                        viewModel.showMessage("امکان باز کردن اپلیکیشن پیامک وجود ندارد.")
                    }
                },
                onSendBulkSms = { selected ->
                    val opened = OverdueReminderEngine.openBulkSmsForCandidates(
                        context = context,
                        buildingId = bldId,
                        buildingName = bldName,
                        candidates = selected,
                        policy = activeFinancePolicy,
                        rule = reminderRule,
                        expenses = allExpenses,
                        store = overdueReminderStore,
                        formatCurrency = { viewModel.formatCurrency(it) }
                    )
                    if (opened) {
                        viewModel.showMessage("اپلیکیشن پیامک گروهی برای ${PersianDateUtil.formatInt(selected.size)} واحد باز شد.")
                    } else {
                        viewModel.showMessage("امکان باز کردن اپلیکیشن پیامک وجود ندارد.")
                    }
                },
                onDismiss = { onStateChange(state.copy(showOverdueReminderDispatchDialog = false)) }
            )
        }

        if (state.showOverdueReminderHistoryDialog) {
            OverdueReminderHistoryDialog(
                logs = reminderLogs,
                formatCurrency = { viewModel.formatCurrency(it) },
                onClearLogs = {
                    overdueReminderStore.clearLogs(bldId)
                    viewModel.showMessage("تاریخچه ارسال یادآورها پاک شد.")
                },
                onDismiss = { onStateChange(state.copy(showOverdueReminderHistoryDialog = false)) }
            )
        }
    }

    if (maintenanceEnhancementsStore != null && (state.showAddEditWarrantyDialog || state.editingWarranty != null)) {
        val bldId = building?.id.orEmpty()
        val prefillOrder = state.warrantyPrefillOrder
        AddEditWarrantyDialog(
            initialRecord = state.editingWarranty,
            prefillOrderId = prefillOrder?.id.orEmpty(),
            prefillOrderCode = prefillOrder?.orderCode.orEmpty(),
            prefillVendor = prefillOrder?.vendorCompany?.ifBlank { prefillOrder.technicianName }.orEmpty(),
            prefillUnitNumber = prefillOrder?.unitNumber ?: 0,
            onSave = { record ->
                if (state.editingWarranty == null) {
                    maintenanceEnhancementsStore.addWarranty(bldId, record)
                    viewModel.showMessage("گارانتی «${record.partName}» با موفقیت ثبت شد.")
                } else {
                    maintenanceEnhancementsStore.updateWarranty(bldId, record)
                    viewModel.showMessage("اطلاعات گارانتی «${record.partName}» به‌روزرسانی شد.")
                }
                onStateChange(
                    state.copy(
                        showAddEditWarrantyDialog = false,
                        editingWarranty = null,
                        warrantyPrefillOrder = null
                    )
                )
            },
            onDismiss = {
                onStateChange(
                    state.copy(
                        showAddEditWarrantyDialog = false,
                        editingWarranty = null,
                        warrantyPrefillOrder = null
                    )
                )
            }
        )
    }

    if (maintenanceEnhancementsStore != null && state.ratingRepairOrder != null) {
        val order = state.ratingRepairOrder
        val bldId = building?.id.orEmpty()
        val reviewerRole = if (currentRole == UserRole.MANAGER) "MANAGER" else "RESIDENT"
        val reviewerName = if (currentRole == UserRole.MANAGER) "مدیر ساختمان" else currentResidentUnit?.residentName.orEmpty().ifBlank { "ساکن" }
        TechnicianReviewDialog(
            technicianName = order.technicianName,
            orderCode = order.orderCode,
            onSubmit = { rating, comment, tags ->
                val matchedTechId = order.technicianId.ifBlank {
                    technicians.firstOrNull {
                        (order.technicianPhone.isNotBlank() && it.phoneNumber == order.technicianPhone) ||
                            it.fullName.equals(order.technicianName, ignoreCase = true)
                    }?.id.orEmpty()
                }
                maintenanceEnhancementsStore.addReview(
                    bldId,
                    TechnicianReview(
                        buildingId = bldId,
                        technicianId = matchedTechId,
                        technicianName = order.technicianName,
                        repairOrderId = order.id,
                        repairOrderCode = order.orderCode,
                        unitNumber = currentResidentUnit?.unitNumber ?: order.unitNumber,
                        reviewerName = reviewerName,
                        reviewerRole = reviewerRole,
                        rating = rating,
                        comment = comment,
                        tags = tags
                    )
                )
                if (currentRole == UserRole.RESIDENT) {
                    viewModel.submitRepairOrderFeedback(order.id, rating, comment)
                }
                viewModel.showMessage("امتیاز و نظر شما برای ${order.technicianName} ثبت شد.")
                onStateChange(state.copy(ratingRepairOrder = null))
            },
            onDismiss = { onStateChange(state.copy(ratingRepairOrder = null)) }
        )
    }

    if (state.showUnifiedNotificationCenter) {
        val activeRoleLabel = when (currentRole) {
            UserRole.MANAGER -> "مدیر ساختمان"
            UserRole.RESIDENT -> currentResidentUnit?.let { "واحد ${PersianDateUtil.formatInt(it.unitNumber)}" } ?: "ساکن واحد"
            UserRole.TECHNICIAN -> "تعمیرکار متخصص"
        }
        UnifiedNotificationCenterDialog(
            items = notificationCenterItems,
            onActionClick = onNotificationCenterAction,
            onDismiss = { onStateChange(state.copy(showUnifiedNotificationCenter = false)) },
            readFingerprints = notificationReadFingerprints,
            onMarkRead = onMarkNotificationRead,
            onMarkAllRead = onMarkAllNotificationsRead,
            onResetReadState = onResetNotificationReadState,
            roleLabel = activeRoleLabel,
            buildingName = building?.name.orEmpty()
        )
    }

    if (maintenanceEnhancementsStore != null && state.showMaintenanceReminderSettingsDialog) {
        val currentMaintSettings by maintenanceEnhancementsStore.settings.collectAsStateWithLifecycle()
        val bldId = building?.id.orEmpty()
        MaintenanceReminderSettingsDialog(
            currentSettings = currentMaintSettings,
            services = scheduledServices,
            onSave = { updated ->
                maintenanceEnhancementsStore.saveSettings(bldId, updated)
                onStateChange(state.copy(showMaintenanceReminderSettingsDialog = false))
                val msg = if (updated.enableServiceDueNotifications || updated.enableInAppMaintenanceBanner) {
                    "تنظیمات یادآور خودکار نگهداری (${PersianDateUtil.formatInt(updated.serviceReminderDaysBefore)} روز قبل از موعد) ذخیره شد."
                } else {
                    "یادآور خودکار نگهداری دوره‌ای غیرفعال شد."
                }
                viewModel.showMessage(msg)
            },
            onDismiss = { onStateChange(state.copy(showMaintenanceReminderSettingsDialog = false)) }
        )
    }

    if (state.viewingTechnicianProfile != null) {
        val tech = state.viewingTechnicianProfile
        val liveTech = technicians.firstOrNull { it.id == tech.id } ?: tech
        val bldId = building?.id.orEmpty()
        TechnicianProfileResumeDialog(
            technician = liveTech,
            resume = liveTechResumes[liveTech.id],
            reviews = liveTechReviews,
            repairOrders = liveRepairOrders,
            scheduledServices = scheduledServices,
            isManagerMode = currentRole == UserRole.MANAGER,
            formatCurrency = { viewModel.formatCurrency(it) },
            onRateTechnicianClick = {
                onStateChange(
                    state.copy(
                        viewingTechnicianProfile = null,
                        ratingTechnician = liveTech
                    )
                )
            },
            onEditResumeClick = if (maintenanceEnhancementsStore != null) {
                {
                    onStateChange(
                        state.copy(
                            viewingTechnicianProfile = null,
                            editingTechnicianResume = liveTech
                        )
                    )
                }
            } else null,
            onEditProfileClick = {
                onStateChange(
                    state.copy(
                        viewingTechnicianProfile = null,
                        editingTechnician = liveTech
                    )
                )
            },
            onDeleteReviewClick = if (currentRole == UserRole.MANAGER && maintenanceEnhancementsStore != null) {
                { review ->
                    maintenanceEnhancementsStore.deleteReview(bldId, review.id)
                    viewModel.showMessage("نظر انتخاب‌شده با موفقیت حذف شد.")
                }
            } else null,
            onDismiss = { onStateChange(state.copy(viewingTechnicianProfile = null)) }
        )
    }

    if (maintenanceEnhancementsStore != null && state.editingTechnicianResume != null) {
        val tech = state.editingTechnicianResume
        val bldId = building?.id.orEmpty()
        EditTechnicianResumeDialog(
            technician = tech,
            initialResume = liveTechResumes[tech.id],
            onSave = { updatedResume ->
                maintenanceEnhancementsStore.saveResume(bldId, updatedResume)
                viewModel.showMessage("رزومه و مدارک «${tech.fullName}» با موفقیت ذخیره شد.")
                onStateChange(
                    state.copy(
                        editingTechnicianResume = null,
                        viewingTechnicianProfile = if (currentRole == UserRole.TECHNICIAN) null else tech
                    )
                )
            },
            onDismiss = {
                onStateChange(
                    state.copy(
                        editingTechnicianResume = null,
                        viewingTechnicianProfile = if (currentRole == UserRole.TECHNICIAN) null else tech
                    )
                )
            }
        )
    }

    if (maintenanceEnhancementsStore != null && state.ratingTechnician != null) {
        val tech = state.ratingTechnician
        val bldId = building?.id.orEmpty()
        val reviewerRole = if (currentRole == UserRole.MANAGER) "MANAGER" else "RESIDENT"
        val reviewerName = if (currentRole == UserRole.MANAGER) "مدیر ساختمان" else currentResidentUnit?.residentName.orEmpty().ifBlank { "ساکن" }
        TechnicianReviewDialog(
            technicianName = tech.fullName,
            orderCode = "",
            onSubmit = { rating, comment, tags ->
                maintenanceEnhancementsStore.addReview(
                    bldId,
                    TechnicianReview(
                        buildingId = bldId,
                        technicianId = tech.id,
                        technicianName = tech.fullName,
                        repairOrderId = "",
                        repairOrderCode = "",
                        unitNumber = currentResidentUnit?.unitNumber ?: 0,
                        reviewerName = reviewerName,
                        reviewerRole = reviewerRole,
                        rating = rating,
                        comment = comment,
                        tags = tags
                    )
                )
                viewModel.showMessage("امتیاز و نظر شما برای ${tech.fullName} ثبت شد.")
                onStateChange(
                    state.copy(
                        ratingTechnician = null,
                        viewingTechnicianProfile = tech
                    )
                )
            },
            onDismiss = {
                onStateChange(
                    state.copy(
                        ratingTechnician = null,
                        viewingTechnicianProfile = tech
                    )
                )
            }
        )
    }
}
