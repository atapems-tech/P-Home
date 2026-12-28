package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.sync.FirestoreSyncSummary
import com.example.data.sync.ParsedSyncErrorDetail
import com.example.data.sync.SyncState
import com.example.ui.theme.OnStatusErrorContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.viewmodel.BuildingViewModel

@Composable
fun SyncErrorDetailsList(errors: List<ParsedSyncErrorDetail>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        errors.forEach { err ->
            var showRaw by remember(err) { mutableStateOf(false) }
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = StatusErrorContainer.copy(alpha = 0.45f)),
                border = BorderStroke(1.dp, StatusError.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = err.userFriendlyTitle,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = OnStatusErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(shape = RoundedCornerShape(6.dp), color = StatusError.copy(alpha = 0.15f)) {
                            Text(
                                text = err.code,
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusError,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "بخش: ${err.collectionLabel} • عملیات: ${err.operation}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(text = "علت: ${err.userFriendlyCause}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        text = "راه‌حل: ${err.remediationAction}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    TextButton(
                        onClick = { showRaw = !showRaw },
                        modifier = Modifier.heightIn(min = 36.dp)
                    ) {
                        Icon(
                            imageVector = if (showRaw) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (showRaw) "بستن جزئیات فنی" else "مشاهده جزئیات فنی", fontSize = 11.sp)
                    }
                    AnimatedVisibility(visible = showRaw) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.Black.copy(alpha = 0.06f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Path: ${err.path}\n${err.rawTechnicalError}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SyncAndDiagnosticsModalHost(
    state: AppModalDialogsState,
    onStateChange: (AppModalDialogsState) -> Unit,
    viewModel: BuildingViewModel,
    buildingName: String,
    isManagerOnline: Boolean,
    isCloudConnected: Boolean,
    onConnectGoogleAccount: () -> Unit,
    syncState: SyncState,
    unsyncedRecordsCount: Int,
    lastSyncTimestamp: Long,
    isFirestoreSyncing: Boolean,
    firestoreSyncSummary: FirestoreSyncSummary?
) {
    val context = LocalContext.current
    val isDiscoveringCloud by viewModel.isDiscoveringCloudBuilding.collectAsStateWithLifecycle()
    val diagnosticReport by viewModel.networkDiagnosticReport.collectAsStateWithLifecycle()
    val isRunningDiagnostics by viewModel.isRunningDiagnostics.collectAsStateWithLifecycle()
    val syncErrorDetails by viewModel.syncErrorDetails.collectAsStateWithLifecycle()
    val pendingOfflineCount by viewModel.pendingOfflineSyncCount.collectAsStateWithLifecycle()
    val activeSyncError by viewModel.activeSyncError.collectAsStateWithLifecycle()
    val isRetryingQueue by viewModel.isOfflineQueueFlushing.collectAsStateWithLifecycle()
    val offlineQueueOps = remember(pendingOfflineCount, state.showServerStatusDialog) {
        if (state.showServerStatusDialog) viewModel.getPendingOfflineSyncOps(context) else emptyList()
    }

    if (state.showServerStatusDialog) {
        SyncStatusDashboardDialog(
            isOnline = isManagerOnline,
            isCloudConnected = isCloudConnected,
            onConnectGoogleAccount = onConnectGoogleAccount,
            syncState = syncState,
            unsyncedCount = unsyncedRecordsCount,
            lastSyncTimestamp = lastSyncTimestamp,
            onTriggerSync = { viewModel.triggerBidirectionalSync() },
            onDismiss = { onStateChange(state.copy(showServerStatusDialog = false)) },
            onTriggerFirestoreSync = { viewModel.triggerFirestoreSync() },
            isFirestoreSyncing = isFirestoreSyncing,
            firestoreSummary = firestoreSyncSummary,
            isDiscoveringCloudBuilding = isDiscoveringCloud,
            onDiscoverBuildingFromCloud = { viewModel.recoverBuildingFromCloud() },
            syncErrorDetails = syncErrorDetails,
            onOpenNetworkDiagnostics = {
                onStateChange(state.copy(showServerStatusDialog = false, showNetworkDiagnosticsDialog = true))
            },
            offlineQueueOps = offlineQueueOps,
            activeSyncError = activeSyncError,
            isRetryingQueue = isRetryingQueue,
            onRetryOfflineQueue = { viewModel.retryOfflineSyncQueue(context) }
        )
    }

    if (state.showNetworkDiagnosticsDialog) {
        NetworkDiagnosticsDialog(
            buildingName = buildingName,
            report = diagnosticReport,
            syncErrorDetails = syncErrorDetails,
            isRunning = isRunningDiagnostics,
            isCloudConnected = isCloudConnected,
            onRunDiagnostics = { viewModel.runNetworkDiagnostics(context) },
            onRetrySync = { viewModel.triggerBidirectionalSync() },
            onConnectGoogleAccount = onConnectGoogleAccount,
            onShowMessage = { viewModel.showMessage(it) },
            onDismiss = { onStateChange(state.copy(showNetworkDiagnosticsDialog = false)) }
        )
    }
}
