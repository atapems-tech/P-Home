package com.example.ui.viewmodel

import android.content.Context
import com.example.data.repository.BuildingRepository
import com.example.data.sync.CloudInviteResolutionResult
import com.example.data.sync.DiscoveredBuildingResult
import com.example.data.sync.FirestoreSyncSummary
import com.example.data.sync.NetworkDiagnosticReport
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * هماهنگ‌کننده ارتباط بین‌دستگاهی هنگام ورود با حساب گوگل، ارسال درخواست عضویت معوق،
 * بازیابی ساختمان از کلود روی گوشی دوم و استعلام ابری کدهای دعوت کوتاه (PARMIS-...).
 */
class CrossDeviceSessionCoordinator(
    private val repository: BuildingRepository,
    private val scope: CoroutineScope,
    private val onMessage: (String) -> Unit
) {
    fun handlePostGoogleLogin(
        user: FirebaseUser,
        role: UserRole,
        unitId: String,
        isDiscoveringState: MutableStateFlow<Boolean>,
        isSyncingState: MutableStateFlow<Boolean>,
        summaryState: MutableStateFlow<FirestoreSyncSummary?>,
        onBuildingRecovered: (DiscoveredBuildingResult) -> Unit,
        onTechnicianMatched: (String) -> Unit
    ) {
        scope.launch {
            // ۱. اگر پیش از ورود به گوگل درخواست عضویت با QR/لینک ثبت شده، فوری به سرور بفرست
            val pendingDraft = repository.authPreferences.getPendingCloudJoinRequest()
            if (pendingDraft != null) {
                val res = repository.crossDevice.submitCloudJoinRequest(
                    buildingId = pendingDraft.buildingId,
                    inviteToken = pendingDraft.inviteToken,
                    residentName = pendingDraft.residentName,
                    residentPhone = pendingDraft.residentPhone,
                    unitNumber = pendingDraft.unitNumber,
                    requestedRole = pendingDraft.requestedRole
                )
                if (res.isSuccess) {
                    repository.authPreferences.clearPendingCloudJoinRequest()
                    onMessage("درخواست عضویت واحد ${pendingDraft.unitNumber} برای مدیر ساختمان ارسال شد.")
                }
            }

            // ۲. اگر ساختمان محلی خالی است (گوشی دوم) یا واحد ساکن نامشخص است، از حساب گوگل بازیابی کن
            val localBld = repository.getPrimaryBuildingSnapshot()
            val needsDiscovery = localBld == null || localBld.id.isBlank() ||
                (role == UserRole.RESIDENT && unitId.isBlank())

            if (needsDiscovery) {
                isDiscoveringState.value = true
                try {
                    val discovered = repository.crossDevice.discoverUserBuildingFromCloud()
                    if (discovered != null) {
                        onBuildingRecovered(discovered)
                        val summary = repository.performFirestoreSync(discovered.building.id)
                        summaryState.value = summary
                        onMessage("ساختمان «${discovered.building.name}» از حساب گوگل بازیابی و همگام‌سازی شد.")
                        return@launch
                    }
                } finally {
                    isDiscoveringState.value = false
                }
            }

            // ۳. در غیر این صورت همگام‌سازی کامل ساختمان موجود انجام شود
            val targetId = localBld?.id.orEmpty()
            if (targetId.isNotBlank()) {
                if (!isSyncingState.value) {
                    isSyncingState.value = true
                    try {
                        summaryState.value = repository.performFirestoreSync(targetId)
                    } finally {
                        isSyncingState.value = false
                    }
                }
                if (role == UserRole.TECHNICIAN) {
                    repository.getTechnicianByUserId(user.uid)?.let { onTechnicianMatched(it.id) }
                }
            } else if (role == UserRole.RESIDENT && pendingDraft != null) {
                val approval = repository.crossDevice.checkJoinRequestApprovalInCloud(pendingDraft.buildingId)
                if (approval != null && approval.status.equals("APPROVED", ignoreCase = true)) {
                    val discovered = repository.crossDevice.discoverUserBuildingFromCloud()
                    if (discovered != null) {
                        onBuildingRecovered(discovered)
                        summaryState.value = repository.performFirestoreSync(discovered.building.id)
                    }
                }
            }
        }
    }

    fun recoverBuildingFromCloud(
        isDiscoveringState: MutableStateFlow<Boolean>,
        summaryState: MutableStateFlow<FirestoreSyncSummary?>,
        onBuildingRecovered: (DiscoveredBuildingResult) -> Unit
    ) {
        if (repository.firebaseAuthManager.currentUser == null) {
            onMessage("برای کشف و بازیابی ساختمان از کلود، ابتدا با حساب گوگل وارد شوید.")
            return
        }
        if (isDiscoveringState.value) return
        isDiscoveringState.value = true
        scope.launch {
            try {
                val discovered = repository.crossDevice.discoverUserBuildingFromCloud()
                if (discovered != null) {
                    onBuildingRecovered(discovered)
                    val summary = repository.performFirestoreSync(discovered.building.id)
                    summaryState.value = summary
                    onMessage("ساختمان «${discovered.building.name}» از حساب گوگل بازیابی و همگام‌سازی شد.")
                } else {
                    val draft = repository.authPreferences.getPendingCloudJoinRequest()
                    if (draft != null) {
                        val req = repository.crossDevice.checkJoinRequestApprovalInCloud(draft.buildingId)
                        if (req != null && req.status.equals("PENDING", ignoreCase = true)) {
                            onMessage("درخواست عضویت شما برای واحد ${draft.unitNumber} ثبت شده و هنوز در انتظار تأیید مدیر روی گوشی اول است.")
                            return@launch
                        }
                    }
                    onMessage("ساختمانی در این حساب گوگل یافت نشد. برای راه‌اندازی جدید فرم را پر کنید یا با لینک/کد دعوت به ساختمان دیگری بپیوندید.")
                }
            } catch (e: Exception) {
                onMessage("خطا در بازیابی ابری ساختمان: ${e.localizedMessage ?: "اتصال اینترنت را بررسی کنید."}")
            } finally {
                isDiscoveringState.value = false
            }
        }
    }

    fun lookupCloudInviteCode(
        code: String,
        onResult: (CloudInviteResolutionResult) -> Unit
    ) {
        scope.launch {
            val result = if (repository.firebaseAuthManager.currentUser == null) {
                CloudInviteResolutionResult(
                    found = false,
                    errorMessage = "برای استعلام کد دعوت کوتاه «${code.trim()}» از کلود، ابتدا با حساب گوگل وارد شوید یا لینک کامل / QR را وارد کنید."
                )
            } else {
                repository.crossDevice.lookupCloudInviteCode(code)
            }
            onResult(result)
        }
    }

    fun runNetworkDiagnostics(
        context: Context,
        buildingId: String,
        summaryState: MutableStateFlow<FirestoreSyncSummary?>,
        isRunningState: MutableStateFlow<Boolean>,
        reportState: MutableStateFlow<NetworkDiagnosticReport?>
    ) {
        if (isRunningState.value) return
        isRunningState.value = true
        scope.launch {
            try {
                val existingErrors = summaryState.value?.errors.orEmpty()
                reportState.value = repository.runNetworkDiagnostics(context, buildingId, existingErrors)
            } catch (e: Exception) {
                onMessage("خطا در اجرای ابزار تشخیص شبکه: ${e.localizedMessage ?: "دوباره تلاش کنید."}")
            } finally {
                isRunningState.value = false
            }
        }
    }
}
