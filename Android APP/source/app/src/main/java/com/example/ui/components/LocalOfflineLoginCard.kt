package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ui.viewmodel.UserRole

@Composable
fun LocalOfflineLoginCard(
    selectedRole: UserRole,
    selectedUnitId: String,
    currentUnitNumber: Int?,
    isSigningIn: Boolean,
    isBiometricAvailable: Boolean,
    onLoginLocally: (role: UserRole, unitId: String, password: String) -> Unit,
    onBiometricLocalLogin: (role: UserRole, unitId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var localPassword by remember(selectedRole, selectedUnitId) { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            HorizontalDivider(modifier = Modifier.weight(1f))
            Text(
                text = "یا ورود محلی / آفلاین",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            HorizontalDivider(modifier = Modifier.weight(1f))
        }

        LiquidGlassCard(
            shape = RoundedCornerShape(18.dp),
            tier = GlassTier.SUBTLE,
            elevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "کارکرد کامل بدون نیاز به اینترنت یا Gmail",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                OutlinedTextField(
                    value = localPassword,
                    onValueChange = { localPassword = it },
                    label = {
                        Text(
                            when (selectedRole) {
                                UserRole.MANAGER -> "رمز ورود محلی مدیر"
                                UserRole.RESIDENT -> if (currentUnitNumber != null) "رمز ورود واحد $currentUnitNumber" else "رمز ورود محلی ساکن"
                                UserRole.TECHNICIAN -> "رمز ورود تعمیرکار"
                            }
                        )
                    },
                    supportingText = {
                        Text(
                            if (selectedRole == UserRole.MANAGER) {
                                "برای مدیر رمز اختصاصی (حداقل ۶ کاراکتر) الزامی است؛ رمز ۱۲۳۴ پذیرفته نمی‌شود"
                            } else {
                                "رمز پیش‌فرض اولیه ساکن/تعمیرکار: ۱۲۳۴ (قابل تغییر در تنظیمات امنیتی)"
                            }
                        )
                    },
                    leadingIcon = {
                        Icon(imageVector = Icons.Default.Lock, contentDescription = null)
                    },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (passwordVisible) "مخفی کردن رمز" else "نمایش رمز"
                            )
                        }
                    },
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = liquidGlassTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("local_password_input")
                )

                OutlinedButton(
                    onClick = { onLoginLocally(selectedRole, selectedUnitId, localPassword) },
                    enabled = !isSigningIn,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("local_sign_in_button")
                ) {
                    Icon(imageVector = Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when (selectedRole) {
                            UserRole.MANAGER -> "ورود محلی مدیر (آفلاین)"
                            UserRole.RESIDENT -> if (currentUnitNumber != null) "ورود محلی واحد $currentUnitNumber (آفلاین)" else "ورود محلی ساکن (آفلاین)"
                            UserRole.TECHNICIAN -> "ورود محلی تعمیرکار (آفلاین)"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }

                if (isBiometricAvailable) {
                    OutlinedButton(
                        onClick = { onBiometricLocalLogin(selectedRole, selectedUnitId) },
                        enabled = !isSigningIn,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("biometric_local_login_button")
                    ) {
                        Icon(imageVector = Icons.Default.Fingerprint, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("ورود سریع با اثر انگشت (آفلاین)", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
