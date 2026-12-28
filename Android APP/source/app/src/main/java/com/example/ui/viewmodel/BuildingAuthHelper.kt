package com.example.ui.viewmodel

import android.app.Activity
import androidx.biometric.BiometricPrompt
import androidx.fragment.app.FragmentActivity
import com.example.data.model.BuildingConfigEntity
import com.example.data.model.BuildingEntity
import com.example.data.model.ManagerProfile
import com.example.data.model.ResidentProfile
import com.example.data.model.UnitEntity
import com.example.data.repository.BuildingRepository
import com.example.data.security.BiometricAuthManager
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * دستیار احراز هویت ترکیبی (ورود با حساب گوگل آنلاین + ورود محلی/آفلاین با رمز و اثر انگشت)،
 * همگام‌سازی پروفایل‌های Firestore و هماهنگی دعوت‌نامه QR.
 */
class BuildingAuthHelper(
    private val repository: BuildingRepository,
    private val scope: CoroutineScope,
    private val onMessage: (String) -> Unit
) {
    private val qrCoordinator = QrInviteAuthCoordinator(repository, scope, onMessage)
    fun attemptAutoGoogleSignIn(
        activity: Activity,
        onSignedIn: (FirebaseUser) -> Unit
    ) {
        repository.firebaseAuthManager.attemptAutoSignIn(
            activity = activity,
            scope = scope,
            onAuthSuccess = onSignedIn
        )
    }

    fun loginWithGoogle(
        activity: Activity,
        role: UserRole,
        targetUnitId: String,
        onLoadingChange: (Boolean) -> Unit,
        onError: (String) -> Unit = {},
        onAuthenticated: (FirebaseUser, UserRole, String) -> Unit
    ) {
        onLoadingChange(true)
        repository.firebaseAuthManager.signInWithGoogle(
            activity = activity,
            role = role,
            targetUnitId = targetUnitId,
            scope = scope,
            onAuthSuccess = { user, authRole, unitId ->
                onLoadingChange(false)
                onAuthenticated(user, authRole, unitId)
            },
            onAuthError = { errorMsg ->
                onLoadingChange(false)
                onError(errorMsg)
                onMessage(errorMsg)
            },
            onAuthCancelled = {
                onLoadingChange(false)
                val cancelMsg = "فرایند ورود با حساب گوگل لغو شد. در صورت نداشتن حساب Gmail یا اینترنت، از بخش «ورود محلی / آفلاین» وارد شوید."
                onError(cancelMsg)
                onMessage(cancelMsg)
            }
        )
    }

    fun verifyAndLoginLocally(
        role: UserRole,
        targetUnitId: String,
        password: String,
        onError: (String) -> Unit,
        onRequirePasswordChange: (UserRole, String) -> Unit,
        onSuccess: (UserRole, String) -> Unit,
        hasExistingBuilding: Boolean = false
    ) {
        if (role == UserRole.RESIDENT && targetUnitId.isBlank()) {
            val err = "هنوز واحدی ثبت یا انتخاب نشده است. از دکمه ورود با لینک یا کد دعوت QR استفاده کنید."
            onError(err)
            onMessage(err)
            return
        }
        val prefs = repository.authPreferences
        val lockKey = prefs.lockoutKey(role, targetUnitId)
        if (prefs.isLockedOut(lockKey)) {
            val secs = prefs.getRemainingLockoutSeconds(lockKey)
            val err = "به دلیل ۵ بار ورود رمز نادرست، ورود محلی تا $secs ثانیه دیگر قفل است."
            onError(err)
            onMessage(err)
            return
        }
        if (role == UserRole.MANAGER && !prefs.hasManagerPassword()) {
            val trimmedPass = password.trim()
            if (trimmedPass == com.example.data.security.AuthPreferences.DEFAULT_INITIAL_PASSWORD) {
                val err = "رمز پیش‌فرض ۱۲۳۴ برای مدیر غیرفعال شده است؛ لطفاً یک رمز اختصاصی حداقل ۶ کاراکتری انتخاب کنید یا با گوگل وارد شوید."
                onError(err)
                onMessage(err)
                return
            }
            if (trimmedPass.isEmpty() && !prefs.isBuildingSetupCompleted() && !hasExistingBuilding) {
                onRequirePasswordChange(UserRole.MANAGER, "")
                return
            }
            val err = if (trimmedPass.isNotEmpty() && !prefs.isBuildingSetupCompleted() && !hasExistingBuilding) {
                "هنوز رمز اختصاصی مدیر تنظیم نشده است؛ فیلد رمز را خالی بگذارید تا رمز اختصاصی اولیه را تعریف کنید."
            } else {
                "هنوز رمز اختصاصی مدیر تنظیم نشده است؛ با حساب گوگل وارد شوید و از بخش تنظیمات امنیتی رمز اختصاصی مدیر را ثبت کنید."
            }
            onError(err)
            onMessage(err)
            return
        }
        val valid = when (role) {
            UserRole.MANAGER -> prefs.verifyManagerPassword(password)
            UserRole.RESIDENT -> prefs.verifyResidentPassword(targetUnitId, password)
            UserRole.TECHNICIAN -> prefs.verifyTechnicianPassword(password)
        }
        if (!valid) {
            val count = prefs.recordFailedLoginAttempt(lockKey)
            val err = if (count >= com.example.data.security.AuthPreferences.MAX_FAILED_ATTEMPTS) {
                val secs = prefs.getRemainingLockoutSeconds(lockKey)
                "تعداد تلاش‌های ناموفق به حد نصاب رسید. حساب به مدت $secs ثانیه قفل شد."
            } else {
                val remaining = com.example.data.security.AuthPreferences.MAX_FAILED_ATTEMPTS - count
                val hint = if (role == UserRole.MANAGER) "رمز اختصاصی مدیر" else "رمز پیش‌فرض اولیه: ۱۲۳۴"
                "رمز عبور محلی نادرست است ($remaining تلاش باقی‌مانده؛ $hint)."
            }
            onError(err)
            onMessage(err)
            return
        }
        prefs.resetLoginAttempts(lockKey)
        val firstLoginDone = when (role) {
            UserRole.MANAGER -> prefs.isManagerFirstLoginDone()
            UserRole.RESIDENT -> prefs.isResidentFirstLoginDone(targetUnitId)
            UserRole.TECHNICIAN -> prefs.isTechnicianFirstLoginDone()
        }
        if (!firstLoginDone) {
            onRequirePasswordChange(role, targetUnitId)
        } else {
            onSuccess(role, targetUnitId)
        }
    }

    fun loginWithBiometricLocal(
        activity: Activity,
        role: UserRole,
        targetUnitId: String,
        residentUnit: UnitEntity?,
        onError: (String) -> Unit,
        onSuccess: (UserRole, String) -> Unit
    ) {
        if (role == UserRole.RESIDENT && (targetUnitId.isBlank() || residentUnit == null)) {
            val msg = "هنوز واحدی ثبت یا انتخاب نشده است. ابتدا واحد را از طریق دعوت‌نامه QR یا پنل مدیریت فعال کنید."
            onError(msg)
            onMessage(msg)
            return
        }
        val fragmentActivity = activity as? FragmentActivity
        if (fragmentActivity == null) {
            val msg = "پنجره احراز هویت بیومتریک در دسترس نیست."
            onError(msg)
            onMessage(msg)
            return
        }
        if (!BiometricAuthManager.isBiometricAvailable(fragmentActivity)) {
            val msg = "حسگر اثر انگشت روی این دستگاه فعال یا ثبت نشده است؛ از رمز محلی استفاده کنید."
            onError(msg)
            onMessage(msg)
            return
        }
        val onBioSuccess = {
            repository.authPreferences.setLastBiometricAuthTime()
            onSuccess(role, targetUnitId)
        }
        val onBioError: (Int, CharSequence) -> Unit = { code, errStr ->
            if (code != BiometricPrompt.ERROR_USER_CANCELED && code != BiometricPrompt.ERROR_NEGATIVE_BUTTON) {
                val msg = "خطای بیومتریک: $errStr"
                onError(msg)
                onMessage(msg)
            }
        }
        val onBioFailed = {
            val msg = "اثر انگشت تأیید نشد؛ لطفاً دوباره تلاش کنید یا رمز محلی وارد نمایید."
            onError(msg)
            onMessage(msg)
        }

        when (role) {
            UserRole.MANAGER -> BiometricAuthManager.authenticateForDashboardAccess(
                activity = fragmentActivity,
                dashboardTitle = "داشبورد مدیریت ساختمان",
                onSuccess = onBioSuccess,
                onError = onBioError,
                onFailed = onBioFailed
            )
            UserRole.RESIDENT -> BiometricAuthManager.authenticateResidentAccess(
                activity = fragmentActivity,
                unitNumber = residentUnit?.unitNumber ?: 0,
                residentName = residentUnit?.residentName ?: "ساکن",
                onSuccess = onBioSuccess,
                onError = onBioError,
                onFailed = onBioFailed
            )
            UserRole.TECHNICIAN -> BiometricAuthManager.showBiometricPrompt(
                activity = fragmentActivity,
                title = "ورود بیومتریک تعمیرکار",
                subtitle = "پنل سرویس‌کاران P-Home",
                onSuccess = onBioSuccess,
                onError = onBioError,
                onFailed = onBioFailed
            )
        }
    }

    fun changePasswordForRole(
        role: UserRole,
        unitId: String,
        currentEntered: String,
        newPassword: String,
        confirmPassword: String
    ): Boolean {
        val prefs = repository.authPreferences
        val lockKey = prefs.lockoutKey(role, unitId)
        if (prefs.isLockedOut(lockKey)) {
            val secs = prefs.getRemainingLockoutSeconds(lockKey)
            onMessage("حساب موقتاً قفل است ($secs ثانیه باقی‌مانده).")
            return false
        }
        val needsCurrentCheck = !(role == UserRole.MANAGER && !prefs.hasManagerPassword())
        val isCurrentValid = if (!needsCurrentCheck) {
            true
        } else {
            when (role) {
                UserRole.MANAGER -> prefs.verifyManagerPassword(currentEntered)
                UserRole.RESIDENT -> prefs.verifyResidentPassword(unitId, currentEntered)
                UserRole.TECHNICIAN -> prefs.verifyTechnicianPassword(currentEntered)
            }
        }
        if (!isCurrentValid) {
            prefs.recordFailedLoginAttempt(lockKey)
            onMessage("رمز عبور فعلی نادرست است.")
            return false
        }
        val trimmedNew = newPassword.trim()
        if (trimmedNew.length < 6 ||
            trimmedNew == com.example.data.security.AuthPreferences.DEFAULT_INITIAL_PASSWORD ||
            trimmedNew != confirmPassword.trim()
        ) {
            onMessage("رمز عبور جدید باید حداقل ۶ کاراکتر باشد، با رمز پیش‌فرض متفاوت باشد و با تکرار آن یکسان باشد.")
            return false
        }
        when (role) {
            UserRole.MANAGER -> prefs.setManagerPassword(trimmedNew)
            UserRole.RESIDENT -> prefs.setResidentPassword(unitId, trimmedNew)
            UserRole.TECHNICIAN -> prefs.setTechnicianPassword(trimmedNew)
        }
        onMessage("رمز عبور محلی با موفقیت به‌روزرسانی شد.")
        return true
    }

    fun submitFirstTimePasswordChange(
        role: UserRole,
        unitId: String,
        newPassword: String,
        confirmPassword: String,
        enableBiometrics: Boolean
    ): Boolean {
        val trimmedNew = newPassword.trim()
        if (trimmedNew.length < 6 ||
            trimmedNew == com.example.data.security.AuthPreferences.DEFAULT_INITIAL_PASSWORD ||
            trimmedNew != confirmPassword.trim()
        ) {
            onMessage("رمز عبور جدید باید حداقل ۶ کاراکتر باشد، با رمز پیش‌فرض ۱۲۳۴ متفاوت باشد و با تکرار آن یکسان باشد.")
            return false
        }
        val prefs = repository.authPreferences
        when (role) {
            UserRole.MANAGER -> prefs.setManagerPassword(trimmedNew)
            UserRole.RESIDENT -> prefs.setResidentPassword(unitId, trimmedNew)
            UserRole.TECHNICIAN -> prefs.setTechnicianPassword(trimmedNew)
        }
        prefs.setBiometricEnabled(enableBiometrics)
        return true
    }

    fun syncUserProfileOnLogin(
        user: FirebaseUser,
        role: UserRole,
        building: BuildingEntity?,
        unit: UnitEntity?
    ) {
        val bldId = building?.id.orEmpty()
        scope.launch(Dispatchers.IO) {
            try {
                when (role) {
                    UserRole.MANAGER -> {
                        val resolvedName = user.displayName ?: building?.managerName ?: "مدیر ساختمان"
                        if (bldId.isNotBlank()) {
                            repository.saveOrUpdatePrimaryManager(
                                buildingId = bldId,
                                fullName = resolvedName,
                                phoneNumber = building?.managerPhone ?: "",
                                email = user.email ?: "",
                                userId = user.uid
                            )
                        }
                        repository.firestoreBuildingRepo.saveManagerProfile(
                            ManagerProfile(
                                userId = user.uid,
                                name = resolvedName,
                                phone = building?.managerPhone ?: "",
                                email = user.email ?: "",
                                buildingId = bldId,
                                role = "MANAGER"
                            )
                        )
                    }
                    UserRole.RESIDENT -> {
                        val targetUnit = unit
                        repository.firestoreBuildingRepo.saveResidentProfile(
                            ResidentProfile(
                                userId = user.uid,
                                name = user.displayName ?: targetUnit?.residentName ?: "ساکن",
                                phone = targetUnit?.residentPhone ?: "",
                                unitId = targetUnit?.id.orEmpty(),
                                unitNumber = targetUnit?.unitNumber ?: 0,
                                buildingId = bldId,
                                role = "RESIDENT"
                            )
                        )
                    }
                    UserRole.TECHNICIAN -> {
                        val matchedByUid = repository.getTechnicianByUserId(user.uid)
                        if (matchedByUid != null) {
                            repository.authPreferences.setLoggedInTechnicianId(matchedByUid.id)
                        } else {
                            val selectedTechId = repository.authPreferences.getLoggedInTechnicianId()
                            val tech = repository.getTechnicianById(selectedTechId)
                            if (tech != null && tech.userId.isBlank()) {
                                repository.registerOrUpdateTechnician(tech.copy(userId = user.uid))
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                // Non-fatal profile sync error surfaced through Firestore logs
            }
        }
    }

    fun restoreQrFromConfig(config: BuildingConfigEntity?): ManagerQrState? =
        qrCoordinator.restoreQrFromConfig(config)

    fun getOrGenerateManagerQr(
        building: BuildingEntity?,
        current: ManagerQrState?,
        forceRegenerate: Boolean,
        validDays: Int = current?.validDays ?: 1,
        onStateUpdated: (ManagerQrState) -> Unit
    ): ManagerQrState = qrCoordinator.getOrGenerateManagerQr(building, current, forceRegenerate, validDays, onStateUpdated)

    fun getOrGenerateResidentQr(building: BuildingEntity?, unit: UnitEntity): String =
        qrCoordinator.getOrGenerateResidentQr(building, unit)

    fun regenerateResidentQr(building: BuildingEntity?, unit: UnitEntity, onComplete: (String) -> Unit) =
        qrCoordinator.regenerateResidentQr(building, unit, onComplete)

    fun processResidentQrActivation(
        qrContent: String,
        building: BuildingEntity?,
        unitNumber: Int,
        residentName: String,
        phone: String,
        onSuccess: (unitId: String) -> Unit = {},
        onError: (errorMessage: String) -> Unit = {}
    ) = qrCoordinator.processResidentQrActivation(qrContent, building, unitNumber, residentName, phone, onSuccess, onError)

    suspend fun reconcileEmptyDatabaseSession(
        selectedResidentUnitId: String,
        selectedTechnicianId: String,
        onReset: (resetAuthSession: Boolean) -> Unit
    ) {
        if (repository.getPrimaryBuildingSnapshot() != null) return
        val prefs = repository.authPreferences
        val hadCompletedSetup = prefs.isBuildingSetupCompleted()
        val hasLegacyIds = selectedResidentUnitId == "unit-1" ||
            selectedResidentUnitId == "unit-2" ||
            selectedTechnicianId == "tech-01"
        if (hadCompletedSetup || hasLegacyIds) {
            prefs.resetForEmptyDatabase()
            onReset(hadCompletedSetup)
        }
    }

    fun canSwitchRole(allowSwitching: Boolean, currentRole: UserRole, targetRole: UserRole): Boolean {
        if (!allowSwitching && targetRole != currentRole) {
            onMessage("تغییر کاربر یا نقش در محیط عملیاتی تنها از طریق خروج و ورود مجدد امکان‌پذیر است.")
            return false
        }
        return true
    }

    fun canSwitchResidentUnit(
        allowSwitching: Boolean,
        hasSession: Boolean,
        currentRole: UserRole,
        currentUnitId: String,
        targetUnitId: String
    ): Boolean {
        if (!allowSwitching && hasSession && currentRole == UserRole.RESIDENT &&
            currentUnitId.isNotBlank() && targetUnitId != currentUnitId
        ) {
            onMessage("در محیط عملیاتی امکان جابه‌جایی بین واحدها بدون خروج از حساب وجود ندارد.")
            return false
        }
        return true
    }

    fun canSwitchTechnician(
        allowSwitching: Boolean,
        hasSession: Boolean,
        currentRole: UserRole,
        currentTechId: String,
        targetTechId: String
    ): Boolean {
        if (!allowSwitching && hasSession && currentRole == UserRole.TECHNICIAN &&
            currentTechId.isNotBlank() && targetTechId != currentTechId
        ) {
            onMessage("در محیط عملیاتی امکان تغییر حساب تعمیرکار بدون خروج وجود ندارد.")
            return false
        }
        return true
    }

    fun prepareInviteDeepLink(
        uriOrPayload: String,
        allowSwitching: Boolean,
        hasSession: Boolean,
        currentRole: UserRole,
        activeQrPayload: String?
    ): String? {
        val trimmed = uriOrPayload.trim()
        if (trimmed.isBlank()) return null
        if (!allowSwitching && hasSession && currentRole != UserRole.RESIDENT) {
            onMessage("برای فعال‌سازی واحد جدید با لینک دعوت، ابتدا از حساب فعلی خارج شوید.")
            return null
        }
        val parsed = repository.relay.parseInvitationQr(trimmed, activeQrPayload)
        onMessage(
            if (parsed.isValid) {
                "دعوت‌نامه مجتمع «${parsed.buildingName}» آماده تکمیل و فعال‌سازی واحد است."
            } else {
                parsed.errorMessage ?: "لینک دعوت باز شد؛ لطفاً اعتبار آن را بررسی کنید."
            }
        )
        return trimmed
    }
}
