package com.example.data.security

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.ui.viewmodel.UserRole
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "FirebaseAuthManager"

/**
 * مدیریت احراز هویت ابری Firebase Auth و ورود با حساب گوگل (Gmail) از طریق Jetpack Credential Manager
 * با رفع تداخل همزمانی auto-sign-in، پشتیبانی از مسیر جایگزین GetGoogleIdOption و خطایابی دقیق فارسی.
 */
class FirebaseAuthManager(
    private val context: Context,
    private val credentialManager: CredentialManager = CredentialManager.create(context)
) {
    private val authInProgress = AtomicBoolean(false)

    @Volatile
    private var autoSignInJob: Job? = null

    private fun getFirebaseAuth(): FirebaseAuth? {
        return try {
            FirebaseAuth.getInstance()
        } catch (e: Exception) {
            Log.w(TAG, "Firebase Auth is unavailable or not yet initialized: ${e.message}")
            null
        }
    }

    val currentUser: FirebaseUser?
        get() = getFirebaseAuth()?.currentUser

    fun isPlayServicesAvailable(): Boolean {
        return try {
            GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
        } catch (_: Throwable) {
            false
        }
    }

    fun observeAuthState(): Flow<FirebaseUser?> = callbackFlow {
        val auth = getFirebaseAuth()
        if (auth == null) {
            trySend(null)
            close()
            return@callbackFlow
        }

        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    /**
     * تلاش خودکار و بی‌صدا برای ورود با حساب گوگل تاییدشده قبلی در شروع برنامه (GetGoogleIdOption)
     */
    fun attemptAutoSignIn(
        activity: Activity,
        scope: CoroutineScope,
        onAuthSuccess: (FirebaseUser) -> Unit,
        onUnavailable: () -> Unit = {}
    ) {
        if (currentUser != null) {
            currentUser?.let(onAuthSuccess)
            return
        }
        if (!isPlayServicesAvailable() || authInProgress.get()) {
            onUnavailable()
            return
        }

        val clientId = readWebClientId()
        if (clientId.isBlank()) {
            onUnavailable()
            return
        }

        val googleIdOption = GetGoogleIdOption.Builder()
            .setServerClientId(clientId)
            .setFilterByAuthorizedAccounts(true)
            .setAutoSelectEnabled(true)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        val prevJob = autoSignInJob
        prevJob?.cancel()
        autoSignInJob = scope.launch {
            prevJob?.join()
            if (!authInProgress.compareAndSet(false, true)) {
                onUnavailable()
                return@launch
            }
            try {
                val result = credentialManager.getCredential(activity, request)
                val credential = result.credential
                if (credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
                    val auth = getFirebaseAuth()
                    val user = auth?.signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                        ?.await()?.user
                    if (user != null) {
                        onAuthSuccess(user)
                    } else {
                        onUnavailable()
                    }
                } else {
                    onUnavailable()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: NoCredentialException) {
                onUnavailable()
            } catch (_: GetCredentialCancellationException) {
                onUnavailable()
            } catch (e: Exception) {
                Log.d(TAG, "Auto Google Sign-In skipped: ${e.message}")
                onUnavailable()
            } finally {
                authInProgress.set(false)
            }
        }
    }

    /**
     * اجرای فرایند تعاملی ورود با حساب کاربری گوگل (ایمیل Gmail) با رفع کامل تداخل لغو auto-sign-in
     * و مسیر جایگزین GetGoogleIdOption برای گوشی‌های با محدودیت Credential Manager.
     */
    fun signInWithGoogle(
        activity: Activity,
        role: UserRole,
        targetUnitId: String,
        scope: CoroutineScope,
        onAuthSuccess: (FirebaseUser, UserRole, String) -> Unit,
        onAuthError: (String) -> Unit,
        onAuthCancelled: () -> Unit = {}
    ) {
        if (!isPlayServicesAvailable()) {
            onAuthError("سرویس‌های Google Play روی این دستگاه فعال یا به‌روز نیست. لطفاً Google Play Services را به‌روزرسانی کنید یا از «ورود محلی / آفلاین» استفاده نمایید.")
            return
        }

        val clientId = readWebClientId()
        if (clientId.isBlank()) {
            onAuthError("شناسه وب کلاینت گوگل یافت نشد. برای ادامه بدون ابر از ورود محلی استفاده کنید.")
            return
        }

        val prevAutoJob = autoSignInJob
        autoSignInJob = null
        prevAutoJob?.cancel()

        scope.launch {
            // Wait for any cancelled auto-sign-in job to release authInProgress cleanly
            runCatching { prevAutoJob?.join() }

            if (!authInProgress.compareAndSet(false, true)) {
                onAuthError("درخواست ورود با گوگل هم‌اکنون در حال پردازش است؛ لطفاً چند لحظه صبر کنید.")
                return@launch
            }
            try {
                val googleIdToken = requestGoogleIdTokenWithFallback(activity, clientId)
                val authCredential = GoogleAuthProvider.getCredential(googleIdToken, null)
                val auth = getFirebaseAuth()
                if (auth != null) {
                    val authResult = auth.signInWithCredential(authCredential).await()
                    val user = authResult.user
                    if (user != null) {
                        Log.i(TAG, "Google Sign-In successful for UID: ${user.uid}, role: $role")
                        onAuthSuccess(user, role, targetUnitId)
                    } else {
                        onAuthError("کاربر معتبری پس از احراز هویت دریافت نشد.")
                    }
                } else {
                    onAuthError("سرویس Firebase Auth در دسترس نیست. از ورود محلی استفاده کنید.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: GetCredentialCancellationException) {
                Log.w(TAG, "Google Sign-In cancelled: ${e.message}", e)
                onAuthCancelled()
            } catch (e: Exception) {
                Log.e(TAG, "Google Sign-In failed: ${e::class.simpleName} - ${e.message}", e)
                onAuthError(mapGoogleSignInError(e))
            } finally {
                authInProgress.set(false)
            }
        }
    }

    private suspend fun requestGoogleIdTokenWithFallback(activity: Activity, clientId: String): String {
        val primaryRequest = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(serverClientId = clientId).build())
            .build()

        val result = try {
            credentialManager.getCredential(activity, primaryRequest)
        } catch (primaryEx: GetCredentialException) {
            val shouldFallback = primaryEx is NoCredentialException ||
                primaryEx is GetCredentialUnsupportedException ||
                primaryEx is GetCredentialProviderConfigurationException ||
                (primaryEx.message?.contains("16:") == true)
            if (!shouldFallback) throw primaryEx

            Log.w(TAG, "Primary SignInWithGoogle failed (${primaryEx::class.simpleName}), trying GetGoogleIdOption fallback")
            val fallbackOption = GetGoogleIdOption.Builder()
                .setServerClientId(clientId)
                .setFilterByAuthorizedAccounts(false)
                .setAutoSelectEnabled(false)
                .build()
            val fallbackRequest = GetCredentialRequest.Builder()
                .addCredentialOption(fallbackOption)
                .build()
            credentialManager.getCredential(activity, fallbackRequest)
        }

        val credential = result.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            return GoogleIdTokenCredential.createFrom(credential.data).idToken
        }
        throw IllegalStateException("نوع اعتبارنامه دریافتی از گوگل نامعتبر است.")
    }

    private fun readWebClientId(): String {
        return try {
            context.getString(R.string.default_web_client_id).trim()
        } catch (_: Exception) {
            ""
        }
    }

    /**
     * خروج امن از حساب کاربری Firebase و پاکسازی وضعیت Credential Manager در بلوک NonCancellable
     */
    fun signOut(
        scope: CoroutineScope,
        onBeforeSignOut: suspend () -> Unit = {},
        onSignOutComplete: () -> Unit = {}
    ) {
        val prevAutoJob = autoSignInJob
        autoSignInJob = null
        prevAutoJob?.cancel()
        scope.launch {
            withContext(NonCancellable) {
                try {
                    onBeforeSignOut()
                } catch (e: Exception) {
                    Log.w(TAG, "Pre-signout cleanup warning: ${e.message}")
                }
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to clear credential state: ${e.message}")
                } finally {
                    try {
                        getFirebaseAuth()?.signOut()
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to sign out from Firebase Auth", e)
                    }
                    onSignOutComplete()
                }
            }
        }
    }

    companion object {
        fun mapGoogleSignInError(error: Throwable): String {
            val msg = error.message.orEmpty()
            val lower = msg.lowercase()
            val isHtmlResponse = lower.contains("<!doctype html") || lower.contains("<html")
            val is403Forbidden = lower.contains("error 403") ||
                lower.contains("403.") ||
                lower.contains("forbidden") ||
                lower.contains("does not have permission to get url") ||
                lower.contains("/identitytoolkit/") ||
                lower.contains("verifyassertion")

            return when {
                is403Forbidden ->
                    "سرور احراز هویت گوگل (Identity Toolkit) درخواست ورود را با خطای ۴۰۳ مسدود کرد. در شبکه ایران معمولاً برای ورود با Gmail لازم است VPN پایدار روشن باشد؛ لطفاً VPN را فعال کرده و دوباره تلاش کنید. (در نسخه Release، تطابق SHA-1 و کلید API در Firebase را هم بررسی کنید یا موقتاً از «ورود محلی / آفلاین» استفاده نمایید.)"

                isHtmlResponse || lower.contains("json conversion failed") ->
                    "پاسخ نامعتبر (صفحه وب/پروکسی به‌جای سرویس گوگل) دریافت شد. اتصال اینترنت، صفحه لاگین وای‌فای یا وضعیت VPN خود را بررسی کرده و دوباره تلاش کنید؛ یا از «ورود محلی / آفلاین» وارد شوید."

                error is FirebaseNetworkException ||
                    lower.contains("network error") ||
                    lower.contains("network_request_failed") ||
                    lower.contains("unable to resolve host") ||
                    lower.contains("timeout") ->
                    "اتصال اینترنت یا دسترسی به سرورهای گوگل برقرار نیست. لطفاً اینترنت (یا در صورت محدودیت شبکه، DNS/VPN) را بررسی کرده و دوباره تلاش کنید."

                lower.contains("developer_error") ||
                    lower.contains("10:") ||
                    lower.contains("status{statuscode=developer_error") ||
                    lower.contains("sha-1") ||
                    lower.contains("signature") ->
                    "خطای احراز هویت امضای برنامه (کد ۱۰). لطفاً از نصب فایل APK اصلی بر روی هر دو گوشی مطمئن شوید یا موقتاً از «ورود محلی» استفاده کنید."

                error is NoCredentialException ->
                    "حساب Gmail فعالی روی این گوشی یافت نشد یا مجوز انتخاب حساب صادر نشد. در تنظیمات گوشی یک حساب Google اضافه کنید یا از «ورود محلی (آفلاین)» وارد شوید."

                error is GetCredentialProviderConfigurationException ->
                    "پیکربندی سرویس Google Identity روی دستگاه آماده نیست. سرویس‌های Google Play را به‌روزرسانی کنید یا از «ورود محلی» استفاده نمایید."

                error is GetCredentialUnsupportedException ->
                    "سرویس Credential Manager روی این نسخه اندروید پشتیبانی کامل ندارد. لطفاً Google Play Services را به‌روز کنید یا از «ورود محلی» استفاده نمایید."

                error is FirebaseAuthException -> when (error.errorCode) {
                    "ERROR_NETWORK_REQUEST_FAILED" ->
                        "عدم دسترسی شبکه به Firebase Auth. اتصال اینترنت (یا در صورت نیاز VPN) را بررسی کنید و دوباره تلاش کنید."
                    "ERROR_USER_DISABLED" ->
                        "این حساب گوگل غیرفعال شده است. با حساب Gmail دیگری وارد شوید."
                    "ERROR_INVALID_CREDENTIAL" ->
                        "توکن احراز هویت گوگل منقضی یا نامعتبر بود؛ لطفاً یک بار دیگر دکمه ورود با گوگل را بزنید."
                    else -> {
                        val safeLocalized = error.localizedMessage?.takeUnless {
                            val l = it.lowercase()
                            l.contains("<html") || l.contains("<!doctype") || it.length > 260
                        } ?: "لطفاً اتصال اینترنت/VPN را بررسی کرده و دوباره تلاش کنید."
                        "خطای ورود گوگل (${error.errorCode}): $safeLocalized"
                    }
                }

                error is GetCredentialException ->
                    "پنجره انتخاب حساب گوگل باز نشد (${error.type.substringAfterLast('.')}). اینترنت و حساب Gmail گوشی را بررسی کنید یا از «ورود محلی» استفاده کنید."

                else ->
                    msg.takeUnless { it.isBlank() || it.length > 260 }
                        ?: "ورود با حساب گوگل (ایمیل) با خطا مواجه شد. اتصال اینترنت/VPN را بررسی کنید یا از ورود محلی استفاده نمایید."
            }
        }
    }
}
