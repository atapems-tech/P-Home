package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.sync.DiagnosticCheckItem
import com.example.data.sync.DiagnosticCheckStatus
import com.example.data.sync.NetworkDiagnosticReport
import com.example.data.sync.NetworkDiagnosticsEngine
import com.example.data.sync.ParsedSyncErrorDetail
import com.example.ui.theme.OnStatusErrorContainer
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NetworkDiagnosticsDialog(
    buildingName: String,
    report: NetworkDiagnosticReport?,
    syncErrorDetails: List<ParsedSyncErrorDetail>,
    isRunning: Boolean,
    isCloudConnected: Boolean,
    onRunDiagnostics: () -> Unit,
    onRetrySync: () -> Unit,
    onConnectGoogleAccount: (() -> Unit)? = null,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss - yyyy/MM/dd", Locale.getDefault()) }

    LaunchedEffect(Unit) {
        if (report == null && !isRunning) onRunDiagnostics()
    }

    val mergedErrors = remember(report, syncErrorDetails) {
        (syncErrorDetails + report?.parsedSyncErrors.orEmpty())
            .distinctBy { "${it.code}|${it.path}|${it.userFriendlyTitle}" }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.NetworkCheck, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(
                        text = "ابزار تشخیص شبکه و اتصال ابری",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "بررسی ارتباط دستگاه، حساب گوگل و سرور فایربیس",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .testTag("network_diagnostics_content"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isRunning && report == null) {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                            Text(
                                text = "در حال تست اتصال اینترنت، پینگ سرور Firestore و بررسی مجوزهای دسترسی...",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                report?.let { diag ->
                    val heroTint = if (diag.overallHealthy) StatusSuccessContainer else StatusWarningContainer
                    val heroAccent = if (diag.overallHealthy) StatusSuccess else StatusError
                    val heroText = if (diag.overallHealthy) OnStatusSuccessContainer else OnStatusWarningContainer

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, heroAccent.copy(alpha = 0.35f)),
                        colors = CardDefaults.cardColors(containerColor = heroTint.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth().testTag("diagnostics_summary_banner")
                    ) {
                        Column(
                            modifier = Modifier
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(heroTint.copy(alpha = 0.75f), heroTint.copy(alpha = 0.35f))
                                    )
                                )
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (diag.overallHealthy) "اتصال ابری سالم و آماده همگام‌سازی" else "مشکل یا هشدار در ارتباط شناسایی شد",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = heroText,
                                    modifier = Modifier.weight(1f)
                                )
                                if (diag.firestoreLatencyMs != null) {
                                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface) {
                                        Text(
                                            text = "${diag.firestoreLatencyMs} ms",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                DiagnosticMetricChip("شبکه: ${diag.transportLabel}", diag.networkConnected)
                                DiagnosticMetricChip(
                                    if (diag.cloudAuthSignedIn) "گوگل: متصل" else "گوگل: قطع",
                                    diag.cloudAuthSignedIn
                                )
                                DiagnosticMetricChip(
                                    if (diag.firestoreReachable) "Firestore: آنلاین" else "Firestore: قطع",
                                    diag.firestoreReachable
                                )
                                DiagnosticMetricChip(
                                    label = when (diag.membershipAclStatus) {
                                        "MANAGER" -> "نقش: مدیر کلود"
                                        "MEMBER" -> "نقش: عضو تأییدشده"
                                        "PENDING" -> "وضعیت: در انتظار تأیید"
                                        else -> "عضویت: نامشخص"
                                    },
                                    positive = diag.buildingCloudAccessible
                                )
                            }
                            Text(
                                text = "آخرین تست: ${timeFormatter.format(Date(diag.runAtTimestamp))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Text(
                        text = "نتیجه بررسی‌های مرحله‌به‌مرحله:",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )

                    diag.checks.forEach { check ->
                        DiagnosticCheckRowCard(check)
                    }
                }

                if (!isCloudConnected && onConnectGoogleAccount != null) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onConnectGoogleAccount()
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text("اتصال حساب گوگل برای دسترسی ابری")
                    }
                }

                if (mergedErrors.isNotEmpty()) {
                    HorizontalDivider()
                    Text(
                        text = "تحلیل دقیق خطاهای همگام‌سازی (${mergedErrors.size}):",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = StatusError
                    )
                    SyncErrorDetailsList(errors = mergedErrors)
                } else if (report != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StatusSuccessContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(18.dp))
                            Text(
                                text = "هیچ خطای همگام‌سازی در آخرین عملیات ثبت نشده است.",
                                style = MaterialTheme.typography.bodySmall,
                                color = OnStatusSuccessContainer
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onRunDiagnostics,
                        enabled = !isRunning,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_run_network_diagnostics")
                    ) {
                        if (isRunning) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("در حال تست...", fontSize = 12.sp)
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("تست مجدد", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedButton(
                        onClick = onRetrySync,
                        enabled = !isRunning,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_diagnostics_retry_sync")
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("همگام‌سازی", fontSize = 12.sp)
                    }
                }

                if (report != null) {
                    OutlinedButton(
                        onClick = {
                            val text = NetworkDiagnosticsEngine.formatShareableReport(report, buildingName)
                            clipboard.setText(AnnotatedString(text))
                            onShowMessage("گزارش کامل تشخیص شبکه در حافظه کپی شد.")
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_copy_diagnostic_report")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("کپی گزارش عیب‌یابی برای ارسال به مدیر", fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("بستن") }
        }
    )
}

@Composable
private fun DiagnosticMetricChip(label: String, positive: Boolean) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (positive) MaterialTheme.colorScheme.surface.copy(alpha = 0.85f) else StatusErrorContainer.copy(alpha = 0.85f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (positive) MaterialTheme.colorScheme.onSurface else OnStatusErrorContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun DiagnosticCheckRowCard(item: DiagnosticCheckItem) {
    val (icon, tint, bg) = when (item.status) {
        DiagnosticCheckStatus.PASSED -> Triple(Icons.Default.CheckCircle, StatusSuccess, StatusSuccessContainer.copy(alpha = 0.35f))
        DiagnosticCheckStatus.WARNING -> Triple(Icons.Default.Warning, StatusWarning, StatusWarningContainer.copy(alpha = 0.4f))
        DiagnosticCheckStatus.FAILED -> Triple(Icons.Default.Error, StatusError, StatusErrorContainer.copy(alpha = 0.45f))
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier.size(26.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
                }
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                item.latencyMs?.let { ms ->
                    Text(text = "$ms ms", style = MaterialTheme.typography.labelSmall, color = tint, fontWeight = FontWeight.Bold)
                }
            }
            Text(text = item.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            item.remediationHint?.let { hint ->
                Text(
                    text = "پیشنهاد رفع مشکل: $hint",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
