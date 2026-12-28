package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.fragment.app.FragmentActivity
import com.example.data.security.BiometricAuthManager
import com.example.data.security.BiometricStatus
import com.example.ui.theme.BrandPrimary
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.UserRole

/**
 * دیالوگ اعتبارسنجی بیومتریک برای دسترسی به داشبورد مدیریت ساختمان و نقش‌های مجاز.
 * این دیالوگ امکان احراز هویت با حسگر بیومتریک دستگاه (اثر انگشت / تشخیص چهره)
 * یا جایگزینی امن با رمز عبور در صورت عدم وجود حسگر یا درخواست کاربر را فراهم می‌نماید.
 */
@Composable
fun BiometricDashboardAuthDialog(
    targetRole: UserRole,
    title: String = if (targetRole == UserRole.MANAGER) "ورود امن به داشبورد مدیریت ساختمان" else "احراز هویت ساکن مجاز",
    subtitle: String = if (targetRole == UserRole.MANAGER) "تأیید هویت مدیر با اثر انگشت یا رمز عبور" else "تأیید هویت ساکن جهت دسترسی به پنل",
    onAuthenticateSuccess: () -> Unit,
    onVerifyPassword: (enteredPassword: String) -> Boolean,
    onDismiss: () -> Unit,
    allowDismiss: Boolean = true,
    dismissButtonText: String = "انصراف و بستن"
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity

    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showPasswordInputSection by remember { mutableStateOf(false) }

    val biometricStatus = remember { BiometricAuthManager.getBiometricStatus(context) }

    fun triggerBiometrics() {
        if (activity == null) {
            errorMessage = "عدم دسترسی به بستر احراز هویت اندروید."
            showPasswordInputSection = true
            return
        }

        when (biometricStatus) {
            BiometricStatus.AVAILABLE -> {
                BiometricAuthManager.authenticateForDashboardAccess(
                    activity = activity,
                    dashboardTitle = if (targetRole == UserRole.MANAGER) "داشبورد مدیریت ساختمان" else "پنل ساکن واحد",
                    onSuccess = {
                        errorMessage = null
                        onAuthenticateSuccess()
                    },
                    onError = { code, errString ->
                        if (code == androidx.biometric.BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                            code == androidx.biometric.BiometricPrompt.ERROR_USER_CANCELED
                        ) {
                            showPasswordInputSection = true
                        } else {
                            errorMessage = "خطای حسگر: $errString"
                            showPasswordInputSection = true
                        }
                    },
                    onFailed = {
                        errorMessage = "اثر انگشت شناسایی نشد. مجدداً تلاش کرده یا رمز عبور را وارد فرمایید."
                        showPasswordInputSection = true
                    }
                )
            }
            BiometricStatus.NOT_ENROLLED -> {
                errorMessage = "حسگر موجود است، اما اثر انگشتی در تنظیمات اندروید ثبت نشده است."
                showPasswordInputSection = true
            }
            BiometricStatus.NO_HARDWARE -> {
                errorMessage = "دستگاه شما فاقد حسگر اثر انگشت است. لطفاً رمز عبور را وارد نمایید."
                showPasswordInputSection = true
            }
            BiometricStatus.UNAVAILABLE -> {
                errorMessage = "حسگر بیومتریک در دسترس نیست. لطفاً با رمز عبور وارد شوید."
                showPasswordInputSection = true
            }
        }
    }

    Dialog(
        onDismissRequest = { if (allowDismiss) onDismiss() },
        properties = DialogProperties(dismissOnBackPress = allowDismiss, dismissOnClickOutside = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
                .testTag("biometric_dashboard_auth_dialog"),
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Biometric security icon
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = "حسگر بیومتریک",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Biometric hardware status badge
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = when (biometricStatus) {
                        BiometricStatus.AVAILABLE -> StatusSuccess.copy(alpha = 0.12f)
                        BiometricStatus.NOT_ENROLLED -> StatusWarning.copy(alpha = 0.15f)
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = when (biometricStatus) {
                                BiometricStatus.AVAILABLE -> Icons.Default.CheckCircle
                                BiometricStatus.NOT_ENROLLED -> Icons.Default.Security
                                else -> Icons.Default.Key
                            },
                            contentDescription = null,
                            tint = when (biometricStatus) {
                                BiometricStatus.AVAILABLE -> StatusSuccess
                                BiometricStatus.NOT_ENROLLED -> StatusWarning
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = BiometricAuthManager.getStatusDescription(biometricStatus),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = when (biometricStatus) {
                                BiometricStatus.AVAILABLE -> StatusSuccess
                                BiometricStatus.NOT_ENROLLED -> StatusWarning
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                // Error message banner
                AnimatedVisibility(visible = errorMessage != null) {
                    errorMessage?.let { error ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = StatusError.copy(alpha = 0.12f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                        ) {
                            Text(
                                text = error,
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusError,
                                modifier = Modifier.padding(10.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Primary Action: Tap to trigger BiometricPrompt
                if (biometricStatus == BiometricStatus.AVAILABLE && activity != null) {
                    Button(
                        onClick = { triggerBiometrics() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("biometric_trigger_sensor_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "لمس حسگر و احراز هویت با اثر انگشت",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                }

                // Password fallback toggle & section
                if (!showPasswordInputSection && biometricStatus == BiometricStatus.AVAILABLE) {
                    TextButton(
                        onClick = { showPasswordInputSection = true },
                        modifier = Modifier.testTag("biometric_use_password_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("استفاده از رمز عبور به جای اثر انگشت")
                    }
                }

                AnimatedVisibility(visible = showPasswordInputSection || biometricStatus != BiometricStatus.AVAILABLE) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 10.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        )

                        Text(
                            text = if (targetRole == UserRole.MANAGER) "ورود رمز عبور مدیر ساختمان:" else "ورود رمز عبور واحد:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        OutlinedTextField(
                            value = passwordInput,
                            onValueChange = {
                                passwordInput = it
                                errorMessage = null
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("biometric_password_input"),
                            label = { Text("رمز عبور") },
                            placeholder = { Text("رمز عبور مدیر") },
                            singleLine = true,
                            leadingIcon = {
                                Icon(imageVector = Icons.Default.Lock, contentDescription = null)
                            },
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = if (passwordVisible) "مخفی‌سازی رمز" else "نمایش رمز"
                                    )
                                }
                            },
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (onVerifyPassword(passwordInput)) {
                                        errorMessage = null
                                        onAuthenticateSuccess()
                                    } else {
                                        errorMessage = "رمز عبور وارد شده نادرست است."
                                    }
                                }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                focusedLabelColor = MaterialTheme.colorScheme.primary
                            ),
                            shape = RoundedCornerShape(12.dp)
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Button(
                            onClick = {
                                if (onVerifyPassword(passwordInput)) {
                                    errorMessage = null
                                    onAuthenticateSuccess()
                                } else {
                                    errorMessage = "رمز عبور وارد شده نادرست است."
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("biometric_verify_password_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                        ) {
                            Icon(imageVector = Icons.Default.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("تأیید رمز عبور و بازگشایی", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Cancel Button
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("biometric_cancel_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(dismissButtonText)
                }
            }
        }
    }
}
