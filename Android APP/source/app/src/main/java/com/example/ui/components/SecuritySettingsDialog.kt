package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.fragment.app.FragmentActivity
import com.example.data.security.BiometricAuthManager
import com.example.data.security.BiometricStatus
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.UiAppearanceSettings
import com.example.ui.viewmodel.UserRole

@Composable
fun SecuritySettingsDialog(
    currentRole: UserRole,
    accountName: String,
    isCloudConnected: Boolean = false,
    onConnectGoogleAccount: (() -> Unit)? = null,
    isBiometricEnabled: Boolean,
    isBiometricDashboardLockEnabled: Boolean = true,
    isDarkTheme: Boolean = false,
    hasManagerPassword: Boolean = true,
    uiAppearance: UiAppearanceSettings = UiAppearanceSettings.Default,
    onUpdateUiAppearance: ((UiAppearanceSettings) -> Unit)? = null,
    onResetUiAppearance: (() -> Unit)? = null,
    onToggleDarkTheme: ((Boolean) -> Unit)? = null,
    onToggleBiometrics: (Boolean) -> Unit,
    onToggleBiometricDashboardLock: (Boolean) -> Unit = {},
    onChangePassword: (currentPass: String, newPass: String, confirmPass: String) -> Boolean,
    onLogout: () -> Unit,
    onDismiss: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val needsInitialManagerPassword = currentRole == UserRole.MANAGER && !hasManagerPassword

    var showChangePasswordSection by remember { mutableStateOf(needsInitialManagerPassword) }

    val biometricStatus = remember { BiometricAuthManager.getBiometricStatus(context) }

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
                .testTag("security_settings_dialog"),
            shape = RoundedCornerShape(24.dp),
            tier = GlassTier.DENSE,
            elevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .glassInnerWell(shape = CircleShape, accentTint = MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "تنظیمات امنیتی و دسترسی",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "حساب فعال: $accountName",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isCloudConnected) StatusSuccess.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (isCloudConnected) Icons.Default.CloudDone else Icons.Default.CloudOff,
                                contentDescription = null,
                                tint = if (isCloudConnected) StatusSuccess else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isCloudConnected) "متصل به حساب ابری گوگل و همگام‌سازی Firestore" else "حالت آفلاین / محلی (ذخیره‌سازی بومی روی دستگاه)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (!isCloudConnected && onConnectGoogleAccount != null) {
                            OutlinedButton(
                                onClick = {
                                    onDismiss()
                                    onConnectGoogleAccount()
                                },
                                modifier = Modifier.fillMaxWidth().testTag("dialog_connect_google_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(imageVector = Icons.Default.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("اتصال حساب گوگل برای همگام‌سازی ابری")
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = DividerDefaults.color.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(14.dp))

                // Biometric Setting Tile
                Text(
                    text = "احراز هویت بیومتریک (اثر انگشت)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Fingerprint,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "ورود با اثر انگشت یا چهره",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = when (biometricStatus) {
                                        BiometricStatus.AVAILABLE -> "حسگر فعال و آماده استفاده است"
                                        BiometricStatus.NOT_ENROLLED -> "حسگر موجود است، اما اثر انگشتی ثبت نشده"
                                        BiometricStatus.NO_HARDWARE -> "این دستگاه فاقد حسگر اثر انگشت است"
                                        BiometricStatus.UNAVAILABLE -> "حسگر موقتاً در دسترس نیست"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (biometricStatus == BiometricStatus.AVAILABLE) StatusSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Switch(
                            checked = isBiometricEnabled,
                            onCheckedChange = { onToggleBiometrics(it) },
                            modifier = Modifier.testTag("dialog_biometric_switch")
                        )
                    }
                }

                // Biometric Dashboard Lock Toggle (specifically for securing Building Management Dashboard)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "قفل بیومتریک داشبورد مدیریت",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "الزام تأیید اثر انگشت هنگام جابجایی به پنل مدیریت ساختمان",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Switch(
                            checked = isBiometricDashboardLockEnabled,
                            onCheckedChange = { onToggleBiometricDashboardLock(it) },
                            modifier = Modifier.testTag("dialog_biometric_dashboard_lock_switch")
                        )
                    }
                }

                // App UI Appearance Settings (Theme Mode, Accent Palette, Glass Intensity, Text Scale, Animations)
                if (onUpdateUiAppearance != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = DividerDefaults.color.copy(alpha = 0.5f))
                    Spacer(modifier = Modifier.height(14.dp))
                    UiAppearanceSettingsSection(
                        appearance = uiAppearance,
                        onUpdateAppearance = onUpdateUiAppearance,
                        onResetAppearance = { onResetUiAppearance?.invoke() }
                    )
                } else if (onToggleDarkTheme != null) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "ظاهر و پوسته برنامه",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (isDarkTheme) Icons.Default.DarkMode else Icons.Default.LightMode,
                                    contentDescription = null,
                                    tint = if (isDarkTheme) StatusWarning else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = if (isDarkTheme) "حالت تاریک (شب)" else "حالت روشن (روز)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (isDarkTheme) "مناسب محیط‌های کم‌نور" else "سازگار با روشنایی روز و وضوح بالا",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Switch(
                                checked = isDarkTheme,
                                onCheckedChange = { onToggleDarkTheme(it) },
                                modifier = Modifier.testTag("dialog_dark_theme_switch")
                            )
                        }
                    }
                }


                if (biometricStatus == BiometricStatus.AVAILABLE && activity != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            BiometricAuthManager.authenticateForDashboardAccess(
                                activity = activity,
                                dashboardTitle = "داشبورد مدیریت ساختمان",
                                onSuccess = {
                                    onShowMessage("احراز هویت بیومتریک با موفقیت انجام شد و دسترسی مجاز است!")
                                },
                                onError = { code, msg ->
                                    if (code != androidx.biometric.BiometricPrompt.ERROR_USER_CANCELED &&
                                        code != androidx.biometric.BiometricPrompt.ERROR_NEGATIVE_BUTTON
                                    ) {
                                        onShowMessage("خطای احراز هویت: $msg")
                                    }
                                },
                                onFailed = {
                                    onShowMessage("اثر انگشت مطابقت نداشت. لطفاً دوباره تلاش نمایید.")
                                }
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dialog_test_biometric_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("آزمایش حسگر اثر انگشت / چهره")
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
                HorizontalDivider(color = DividerDefaults.color.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(16.dp))

                // Password Change Section Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(imageVector = Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = if (needsInitialManagerPassword) "تنظیم رمز اختصاصی مدیر (الزامی)" else "تغییر رمز عبور حساب",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            if (needsInitialManagerPassword) {
                                Text(
                                    text = "رمز پیش‌فرض ۱۲۳۴ غیرفعال است؛ یک رمز جدید ثبت کنید.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusWarning
                                )
                            }
                        }
                    }
                    TextButton(onClick = { showChangePasswordSection = !showChangePasswordSection }) {
                        Text(if (showChangePasswordSection) "بستن فرم" else if (needsInitialManagerPassword) "تنظیم رمز" else "تغییر رمز")
                    }
                }

                PasswordChangeFormSection(
                    visible = showChangePasswordSection,
                    requireCurrentPassword = !needsInitialManagerPassword,
                    onChangePassword = onChangePassword,
                    onPasswordChangedSuccess = { showChangePasswordSection = false }
                )

                Spacer(modifier = Modifier.height(18.dp))
                HorizontalDivider(color = DividerDefaults.color.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(16.dp))

                // Logout Action
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onLogout()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_logout_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError),
                    border = androidx.compose.foundation.BorderStroke(1.dp, StatusError.copy(alpha = 0.5f))
                ) {
                    Icon(imageVector = Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = StatusError, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("خروج از حساب کاربری", fontWeight = FontWeight.Bold, color = StatusError)
                }

                Spacer(modifier = Modifier.height(8.dp))

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("بستن پنجره")
                }
            }
        }
    }
}
