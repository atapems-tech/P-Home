package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * پاک‌سازی دفاعی پیام‌های خطای احراز هویت تا هیچ صفحه HTML یا کد خام HTTP 403 در رابط کاربری نمایش داده نشود.
 */
fun sanitizeAuthErrorMessage(rawMessage: String): String {
    val lower = rawMessage.lowercase()
    val hasHtml = lower.contains("<!doctype") || lower.contains("<html") || lower.contains("<body")
    val is403 = lower.contains("403") ||
        lower.contains("forbidden") ||
        lower.contains("identitytoolkit") ||
        lower.contains("verifyassertion")
    return when {
        is403 -> "دسترسی به سرور احراز هویت گوگل با خطای ۴۰۳ مسدود شد. اگر در ایران هستید لطفاً VPN پایدار را روشن کرده و دوباره تلاش کنید. در غیر این صورت می‌توانید موقتاً از «ورود محلی / آفلاین» استفاده کنید."
        hasHtml || lower.contains("json conversion failed") -> "پاسخ نامعتبر از شبکه یا پروکسی دریافت شد. اتصال اینترنت، صفحه ورود وای‌فای یا وضعیت VPN را بررسی کنید."
        rawMessage.length > 320 -> rawMessage.take(280).trimEnd() + "…"
        else -> rawMessage
    }
}

private fun isConnectivityOr403Error(message: String): Boolean {
    val lower = message.lowercase()
    return lower.contains("403") ||
        lower.contains("۴۰۳") ||
        lower.contains("vpn") ||
        lower.contains("forbidden") ||
        lower.contains("identitytoolkit") ||
        lower.contains("شبکه") ||
        lower.contains("اینترنت")
}

@Composable
fun AuthErrorBanner(
    message: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (message.isNullOrBlank()) return

    val safeMessage = remember(message) { sanitizeAuthErrorMessage(message) }
    val showQuickChecklist = remember(message) { isConnectivityOr403Error(message) || isConnectivityOr403Error(safeMessage) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("auth_error_banner")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (showQuickChecklist) Icons.Default.WifiOff else Icons.Default.ErrorOutline,
                    contentDescription = "خطای ورود",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (showQuickChecklist) {
                            "خطا در اتصال به سرویس ورود گوگل (۴۰۳ / شبکه)"
                        } else {
                            "خطا در ورود آنلاین (حساب گوگل / Gmail)"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = safeMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.testTag("auth_error_message_text")
                    )

                    if (showQuickChecklist) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_error_403_checklist")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "راهکار سریع:",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "۱. روشن بودن VPN پایدار (سرور غیرایران) را بررسی کنید.\n۲. در نسخه نصبی Release از تطابق امضای SHA-1 در Firebase مطمئن شوید.\n۳. تا زمان برقراری اتصال، از بخش «ورود محلی / آفلاین» بدون نیاز به اینترنت استفاده نمایید.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("auth_error_dismiss_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "بستن پیام خطا",
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ResidentQrInvitePromptCard(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onClick() }
            .testTag("btn_resident_first_login_qr")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.QrCode2,
                        contentDescription = "اسکن کد QR دعوت مدیر",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "اتصال واحد با کد QR مدیر",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "برای فعال‌سازی واحد جدید، کد دعوت ۲۴ ساعته مدیر را اسکن کنید.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
