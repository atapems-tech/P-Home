package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
fun SyncStatusDashboardCard(
    isOnline: Boolean,
    syncState: SyncState,
    unsyncedCount: Int,
    lastSyncTimestamp: Long,
    onTriggerSync: () -> Unit,
    onOpenFullDashboard: (() -> Unit)? = null,
    onTriggerFirestoreSync: (() -> Unit)? = null,
    isFirestoreSyncing: Boolean = false,
    firestoreSummary: FirestoreSyncSummary? = null,
    onOpenNetworkDiagnostics: (() -> Unit)? = null,
    offlineQueueCount: Int = 0,
    activeSyncError: String? = null,
    isRetryingQueue: Boolean = false,
    onRetryOfflineQueue: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isUnifiedSyncing = (syncState is SyncState.Syncing) || isFirestoreSyncing
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss - yyyy/MM/dd", Locale.getDefault()) }
    val formattedLastSync = remember(lastSyncTimestamp) {
        if (lastSyncTimestamp > 0) timeFormatter.format(Date(lastSyncTimestamp)) else "تاکنون انجام نشده"
    }
    val hasCloudSynced = firestoreSummary != null && firestoreSummary.errors.isEmpty()

    val statusContainerColor = if (isOnline) MaterialTheme.colorScheme.surface else StatusErrorContainer.copy(alpha = 0.45f)
    val statusBorderColor = if (isOnline) MaterialTheme.colorScheme.outlineVariant else StatusError.copy(alpha = 0.4f)

    ElevatedCard(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = statusContainerColor),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, statusBorderColor, RoundedCornerShape(16.dp))
            .testTag("sync_status_dashboard_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(if (isOnline) StatusSuccess else StatusError),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surface)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = when {
                                !isOnline -> "حالت آفلاین (ذخیره محلی Room)"
                                hasCloudSynced -> "آنلاین • همگام با ابری Firebase"
                                else -> "آنلاین • آماده همگام‌سازی یکپارچه با فضای ابری"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isOnline) MaterialTheme.colorScheme.onSurface else OnStatusErrorContainer
                        )
                        Text(
                            text = if (isOnline) "داده‌های محلی Room به‌صورت یکپارچه با سرور ابری همگام می‌شوند" else "داده‌ها در حافظه محلی ذخیره و در صف ارسال قرار می‌گیرند",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isOnline) StatusSuccessContainer else StatusErrorContainer
                ) {
                    Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isOnline) Icons.Default.CloudDone else Icons.Default.CloudOff,
                            contentDescription = null,
                            tint = if (isOnline) OnStatusSuccessContainer else OnStatusErrorContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isOnline) "آنلاین" else "آفلاین",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isOnline) OnStatusSuccessContainer else OnStatusErrorContainer
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.CloudUpload,
                            contentDescription = null,
                            tint = if (unsyncedCount > 0) StatusWarning else BrandPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "وظایف در صف همگام‌سازی:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    }

                    if (unsyncedCount > 0) {
                        Surface(shape = RoundedCornerShape(8.dp), color = StatusWarningContainer) {
                            Text(
                                text = "$unsyncedCount رکورد در صف ارسال",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = OnStatusWarningContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    } else {
                        Surface(shape = RoundedCornerShape(8.dp), color = StatusSuccessContainer) {
                            Text(
                                text = "همه رکوردهای محلی همگام هستند",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = OnStatusSuccessContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (isUnifiedSyncing) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).testTag("sync_progress_indicator"),
                        color = BrandPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = "در حال همگام‌سازی یکپارچه دیتابیس Room و کلود...", style = MaterialTheme.typography.labelSmall, color = BrandPrimary)
                } else {
                    val progressValue = if (unsyncedCount == 0) 1.0f else (1.0f / (unsyncedCount + 1))
                    LinearProgressIndicator(
                        progress = { progressValue },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = if (unsyncedCount == 0) StatusSuccess else StatusWarning,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(text = "آخرین همگام‌سازی: $formattedLastSync", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(text = "کش محلی Room: فعال", style = MaterialTheme.typography.labelSmall, color = StatusSuccess, fontWeight = FontWeight.SemiBold)
                }
            }

            when (syncState) {
                is SyncState.Success -> {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(shape = RoundedCornerShape(8.dp), color = StatusSuccessContainer.copy(alpha = 0.65f), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = OnStatusSuccessContainer, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "همگام‌سازی موفق: ${syncState.result.visitorLogsUploaded} لاگ ارسال و ${syncState.result.residentsDownloaded} ساکن به‌روزرسانی شد.",
                                style = MaterialTheme.typography.labelSmall,
                                color = OnStatusSuccessContainer
                            )
                        }
                    }
                }
                is SyncState.Error -> {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(shape = RoundedCornerShape(8.dp), color = StatusErrorContainer.copy(alpha = 0.65f), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = OnStatusErrorContainer, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = syncState.message, style = MaterialTheme.typography.labelSmall, color = OnStatusErrorContainer)
                        }
                    }
                }
                else -> {}
            }

            if (offlineQueueCount > 0 || !activeSyncError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (!activeSyncError.isNullOrBlank()) StatusErrorContainer.copy(alpha = 0.55f) else StatusWarningContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth().testTag("offline_sync_queue_banner")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (offlineQueueCount > 0) {
                                    "${PersianDateUtil.formatInt(offlineQueueCount)} تغییر ابری در صف آفلاین منتظر ارسال است"
                                } else {
                                    "هشدار همگام‌سازی ابری"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (!activeSyncError.isNullOrBlank()) OnStatusErrorContainer else OnStatusWarningContainer
                            )
                            if (!activeSyncError.isNullOrBlank()) {
                                Text(
                                    text = activeSyncError,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OnStatusErrorContainer
                                )
                            }
                        }
                        if (onRetryOfflineQueue != null) {
                            OutlinedButton(
                                onClick = onRetryOfflineQueue,
                                enabled = !isRetryingQueue && !isUnifiedSyncing,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_retry_offline_queue_card")
                            ) {
                                if (isRetryingQueue) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                } else {
                                    Text("تلاش مجدد", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = { onTriggerSync() },
                    enabled = !isUnifiedSyncing,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_trigger_bidirectional_sync")
                ) {
                    if (isUnifiedSyncing) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("در حال همگام‌سازی یکپارچه...", fontSize = 12.sp)
                    } else {
                        Icon(imageVector = Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("همگام‌سازی یکپارچه (محلی و ابری)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (onOpenFullDashboard != null) {
                    OutlinedButton(onClick = onOpenFullDashboard, shape = RoundedCornerShape(10.dp), modifier = Modifier.heightIn(min = 48.dp).testTag("btn_open_sync_details")) {
                        Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("جزئیات", fontSize = 12.sp)
                    }
                }

                if (onOpenNetworkDiagnostics != null) {
                    IconButton(onClick = onOpenNetworkDiagnostics, modifier = Modifier.size(48.dp).testTag("btn_card_network_diagnostics")) {
                        Icon(
                            imageVector = Icons.Default.NetworkCheck,
                            contentDescription = "ابزار تشخیص شبکه و تست اتصال",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (firestoreSummary != null) {
                Spacer(modifier = Modifier.height(6.dp))
                val hasCloudErrors = firestoreSummary.errors.isNotEmpty()
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (hasCloudErrors) StatusErrorContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth().testTag("card_firestore_summary")
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "فایربیس: ${firestoreSummary.uploadedCount} ارسال | ${firestoreSummary.downloadedCount} دریافت",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(text = "${firestoreSummary.syncDurationMs} ms", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (hasCloudErrors) {
                            val firstErr = remember(firestoreSummary) {
                                firestoreSummary.detailedErrors.firstOrNull() ?: SyncErrorParser.parse(firestoreSummary.errors.first())
                            }
                            Text(
                                text = "${firestoreSummary.errors.size} خطای همگام‌سازی: ${firstErr.userFriendlyTitle}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = OnStatusErrorContainer
                            )
                        }
                    }
                }
            }
        }
    }
}
