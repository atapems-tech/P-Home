package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.sync.FirestoreSyncSummary
import com.example.data.sync.ParsedSyncErrorDetail
import com.example.data.sync.PendingSyncOperation
import com.example.data.sync.SyncErrorParser
import com.example.data.sync.SyncState
import com.example.ui.theme.BrandPrimary
import com.example.ui.theme.OnStatusErrorContainer
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import com.example.util.PersianDateUtil
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SyncStatusDashboardDialog(
    isOnline: Boolean,
    isCloudConnected: Boolean = false,
    onConnectGoogleAccount: (() -> Unit)? = null,
    syncState: SyncState,
    unsyncedCount: Int,
    lastSyncTimestamp: Long,
    onTriggerSync: () -> Unit,
    onDismiss: () -> Unit,
    onTriggerFirestoreSync: (() -> Unit)? = null,
    isFirestoreSyncing: Boolean = false,
    firestoreSummary: FirestoreSyncSummary? = null,
    isDiscoveringCloudBuilding: Boolean = false,
    onDiscoverBuildingFromCloud: (() -> Unit)? = null,
    syncErrorDetails: List<ParsedSyncErrorDetail> = emptyList(),
    onOpenNetworkDiagnostics: (() -> Unit)? = null,
    offlineQueueOps: List<PendingSyncOperation> = emptyList(),
    activeSyncError: String? = null,
    isRetryingQueue: Boolean = false,
    onRetryOfflineQueue: (() -> Unit)? = null
) {
    val isUnifiedSyncing = (syncState is SyncState.Syncing) || isFirestoreSyncing
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss - yyyy/MM/dd", Locale.getDefault()) }
    val formattedLastSync = remember(lastSyncTimestamp) {
        if (lastSyncTimestamp > 0) timeFormatter.format(Date(lastSyncTimestamp)) else "ثبت نشده"
    }
    val statusTitle = when {
        !isOnline -> "آفلاین • ذخیره در حافظه محلی"
        isCloudConnected && firestoreSummary?.errors.isNullOrEmpty() -> "آنلاین • متصل و همگام با ابری"
        isCloudConnected -> "آنلاین • متصل به کلود Firebase"
        else -> "آنلاین • حافظه محلی فعال (کلود متصل نیست)"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = if (isOnline) Icons.Default.CloudDone else Icons.Default.CloudOff,
                    contentDescription = null,
                    tint = if (isOnline) StatusSuccess else StatusError,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = "داشبورد وضعیت ارتباط و همگام‌سازی",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isOnline) StatusSuccessContainer.copy(alpha = 0.65f) else StatusErrorContainer.copy(alpha = 0.65f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = statusTitle,
                                fontWeight = FontWeight.Bold,
                                color = if (isOnline) OnStatusSuccessContainer else OnStatusErrorContainer
                            )
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(if (isOnline) StatusSuccess else StatusError)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "آخرین زمان همگام‌سازی: $formattedLastSync",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(text = "وظایف در صف همگام‌سازی:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = "$unsyncedCount رکورد تردد آفلاین",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (unsyncedCount > 0) StatusWarning else StatusSuccess,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        if (isUnifiedSyncing) {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                color = BrandPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(text = "در حال اجرای همگام‌سازی یکپارچه محلی و ابری...", style = MaterialTheme.typography.labelSmall, color = BrandPrimary)
                        } else {
                            LinearProgressIndicator(
                                progress = { if (unsyncedCount == 0) 1.0f else (1.0f / (unsyncedCount + 1)) },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                color = if (unsyncedCount == 0) StatusSuccess else StatusWarning,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                    }
                }

                if (offlineQueueOps.isNotEmpty() || !activeSyncError.isNullOrBlank() || onRetryOfflineQueue != null) {
                    val domainCounts = remember(offlineQueueOps) {
                        offlineQueueOps.groupingBy { it.domain.ifBlank { "عمومی" } }.eachCount()
                    }
                    val maxRetry = remember(offlineQueueOps) { offlineQueueOps.maxOfOrNull { it.retryCount } ?: 0 }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (offlineQueueOps.isNotEmpty()) StatusWarningContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth().testTag("dialog_offline_sync_queue_section")
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    text = "صف تغییرات آفلاین:",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (offlineQueueOps.isNotEmpty()) OnStatusWarningContainer else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (offlineQueueOps.isEmpty()) "خالی" else "${PersianDateUtil.formatInt(offlineQueueOps.size)} مورد منتظر",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (offlineQueueOps.isEmpty()) StatusSuccess else StatusWarning
                                )
                            }
                            if (domainCounts.isNotEmpty()) {
                                val summaryLine = domainCounts.entries.joinToString(" • ") { (domain, count) ->
                                    "$domain: ${PersianDateUtil.formatInt(count)}"
                                }
                                Text(
                                    text = summaryLine,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (maxRetry > 0) {
                                Text(
                                    text = "بیشترین تلاش ارسال ناموفق: ${PersianDateUtil.formatInt(maxRetry)} بار",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusError
                                )
                            }
                            if (!activeSyncError.isNullOrBlank()) {
                                Text(
                                    text = activeSyncError,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OnStatusErrorContainer
                                )
                            }
                            if (onRetryOfflineQueue != null && offlineQueueOps.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = onRetryOfflineQueue,
                                    enabled = !isRetryingQueue && !isUnifiedSyncing,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("dialog_btn_retry_offline_queue")
                                ) {
                                    if (isRetryingQueue) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("در حال ارسال مجدد...")
                                    } else {
                                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("ارسال مجدد صف آفلاین", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                Text(text = "معماری ذخیره‌سازی و پایداری آفلاین (Offline-First):", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "• کلیه سوابق تردد مراجعین و پروفایل ساکنان به صورت بومی در پایگاه داده SQLite/Room در حافظه پایدار دستگاه ذخیره می‌شود.\n" +
                        "• در صورت قطعی اینترنت، تمام امکانات از جمله ثبت تردد، جستجوی ساکنان و صدور مجوز QR بدون وقفه کار می‌کنند.\n" +
                        "• با برقراری مجدد ارتباط (آنلاین شدن گوشی مدیر)، رکوردهای آفلاین به طور خودکار به سرور ارسال شده و کش ساکنان به‌روزرسانی می‌گردد.",
                    style = MaterialTheme.typography.bodySmall,
                    lineHeight = 20.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalDivider()

                Button(
                    onClick = { onTriggerSync() },
                    enabled = !isUnifiedSyncing && isOnline,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("dialog_btn_bidirectional_sync")
                ) {
                    if (isUnifiedSyncing) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("در حال همگام‌سازی یکپارچه...")
                    } else {
                        Icon(imageVector = Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isCloudConnected) "همگام‌سازی یکپارچه (محلی و ابری)" else "همگام‌سازی پایگاه محلی")
                    }
                }

                if (isCloudConnected && onDiscoverBuildingFromCloud != null) {
                    OutlinedButton(
                        onClick = onDiscoverBuildingFromCloud,
                        enabled = !isDiscoveringCloudBuilding && !isUnifiedSyncing,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_sync_dialog_discover_cloud")
                    ) {
                        if (isDiscoveringCloudBuilding) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("در حال بازیابی ساختمان از حساب گوگل...")
                        } else {
                            Text("بازیابی / کشف ساختمان از حساب گوگل")
                        }
                    }
                }

                if (onOpenNetworkDiagnostics != null) {
                    OutlinedButton(
                        onClick = onOpenNetworkDiagnostics,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_sync_dialog_network_diagnostics")
                    ) {
                        Icon(Icons.Default.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ابزار تشخیص شبکه و تست اتصال فایربیس")
                    }
                }

                if (onTriggerFirestoreSync != null && !isCloudConnected && onConnectGoogleAccount != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "برای همگام‌سازی ابری مستقیم با Firebase Firestore، حساب گوگل خود را متصل کنید (در غیر این صورت همه اطلاعات به‌صورت آفلاین در حافظه محلی ذخیره می‌شوند).",
                                style = MaterialTheme.typography.bodySmall
                            )
                            OutlinedButton(
                                onClick = {
                                    onDismiss()
                                    onConnectGoogleAccount()
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_sync_dialog_connect_google")
                            ) {
                                Text("اتصال حساب گوگل برای همگام‌سازی ابری")
                            }
                        }
                    }
                }

                if (firestoreSummary != null) {
                    Card(
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth().testTag("dialog_firestore_summary_card")
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "نتیجه آخرین همگام‌سازی ابری فایربیس:",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "• رکوردهای ارسالی به فایربیس: ${firestoreSummary.uploadedCount}\n" +
                                    "• رکوردهای دریافتی از فایربیس: ${firestoreSummary.downloadedCount}\n" +
                                    "• زمان اجرای فرایند: ${firestoreSummary.syncDurationMs} میلی‌ثانیه",
                                style = MaterialTheme.typography.bodySmall,
                                lineHeight = 18.sp
                            )
                            val displayErrors = remember(syncErrorDetails, firestoreSummary) {
                                if (syncErrorDetails.isNotEmpty()) syncErrorDetails
                                else if (firestoreSummary.detailedErrors.isNotEmpty()) firestoreSummary.detailedErrors
                                else firestoreSummary.errors.map { SyncErrorParser.parse(it) }
                            }
                            if (displayErrors.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "خطاها و هشدارهای همگام‌سازی (${displayErrors.size}):",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = StatusError
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                SyncErrorDetailsList(errors = displayErrors)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("بستن") }
        }
    )
}
