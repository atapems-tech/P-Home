package com.example.data.security

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

enum class BiometricStatus {
    AVAILABLE,
    NO_HARDWARE,
    NOT_ENROLLED,
    UNAVAILABLE
}

object BiometricAuthManager {

    private const val STRONG_AUTHENTICATORS = BiometricManager.Authenticators.BIOMETRIC_STRONG

    fun getBiometricStatus(context: Context): BiometricStatus {
        val biometricManager = BiometricManager.from(context)
        return when (biometricManager.canAuthenticate(STRONG_AUTHENTICATORS)) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricStatus.AVAILABLE
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricStatus.NOT_ENROLLED
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> BiometricStatus.NO_HARDWARE
            else -> BiometricStatus.UNAVAILABLE
        }
    }

    fun isBiometricAvailable(context: Context): Boolean {
        return getBiometricStatus(context) == BiometricStatus.AVAILABLE
    }

    fun getStatusDescription(status: BiometricStatus): String {
        return when (status) {
            BiometricStatus.AVAILABLE -> "حسگر بیومتریک قوی فعال و آماده استفاده است"
            BiometricStatus.NOT_ENROLLED -> "حسگر موجود است، اما اثر انگشتی در تنظیمات ثبت نشده"
            BiometricStatus.NO_HARDWARE -> "این دستگاه فاقد حسگر بیومتریک کلاس ۳ (قوی) است"
            BiometricStatus.UNAVAILABLE -> "حسگر بیومتریک موقتاً در دسترس نیست"
        }
    }

    fun showBiometricPrompt(
        activity: FragmentActivity,
        title: String = "ورود با اثر انگشت",
        subtitle: String = "احراز هویت هوشمند P-Home",
        description: String = "لطفاً اثر انگشت خود را روی حسگر قرار دهید تا هویت شما تأیید شود.",
        negativeButtonText: String = "ورود با رمز عبور",
        onSuccess: () -> Unit,
        onError: (errorCode: Int, errString: CharSequence) -> Unit,
        onFailed: () -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setDescription(description)
            .setNegativeButtonText(negativeButtonText)
            .setAllowedAuthenticators(STRONG_AUTHENTICATORS)
            .setConfirmationRequired(false)
            .build()

        val biometricPrompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    onError(errorCode, errString)
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    onFailed()
                }
            }
        )

        val cryptoObject = CryptoAndKeystoreHelper.createBiometricCryptoObject()
        if (cryptoObject != null) {
            biometricPrompt.authenticate(promptInfo, cryptoObject)
        } else {
            biometricPrompt.authenticate(promptInfo)
        }
    }

    /**
     * احراز هویت بیومتریک جهت حفاظت از دسترسی به داشبورد و تنظیمات مدیریت ساختمان
     */
    fun authenticateForDashboardAccess(
        activity: FragmentActivity,
        dashboardTitle: String = "داشبورد مدیریت ساختمان",
        onSuccess: () -> Unit,
        onError: (errorCode: Int, errString: CharSequence) -> Unit,
        onFailed: () -> Unit
    ) {
        showBiometricPrompt(
            activity = activity,
            title = "احراز هویت بیومتریک مدیر",
            subtitle = "دسترسی به $dashboardTitle",
            description = "جهت ورود به پنل و مشاهده اطلاعات مالی و محرمانه ساختمان، اثر انگشت خود را تأیید فرمایید.",
            negativeButtonText = "ورود با رمز عبور",
            onSuccess = onSuccess,
            onError = onError,
            onFailed = onFailed
        )
    }

    /**
     * احراز هویت بیومتریک برای ساکنان مجاز ساختمان
     */
    fun authenticateResidentAccess(
        activity: FragmentActivity,
        unitNumber: Int,
        residentName: String,
        onSuccess: () -> Unit,
        onError: (errorCode: Int, errString: CharSequence) -> Unit,
        onFailed: () -> Unit
    ) {
        showBiometricPrompt(
            activity = activity,
            title = "احراز هویت بیومتریک ساکن",
            subtitle = "واحد $unitNumber • $residentName",
            description = "جهت ورود به داشبورد ساکنان، مشاهده صورت‌حساب‌ها و ثبت درخواست، اثر انگشت خود را تأیید نمایید.",
            negativeButtonText = "ورود با رمز عبور",
            onSuccess = onSuccess,
            onError = onError,
            onFailed = onFailed
        )
    }
}
