package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraControl
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.BuildingEntity
import com.example.data.model.UnitEntity
import com.example.data.sync.ResidentAccessQrData
import com.example.data.sync.StoreAndForwardRelay
import com.example.data.sync.VisitorPassQrData

sealed class ScannedAccessVerificationResult {
    data class ResidentVerified(val data: ResidentAccessQrData, val unit: UnitEntity?) : ScannedAccessVerificationResult()
    data class VisitorVerified(val data: VisitorPassQrData, val hostUnit: UnitEntity?) : ScannedAccessVerificationResult()
    data class BuildingInviteVerified(val buildingName: String, val token: String, val isExpired: Boolean) : ScannedAccessVerificationResult()
    data class InvalidCode(val rawContent: String, val errorMessage: String) : ScannedAccessVerificationResult()
}

@Composable
fun ManagerAccessScannerDialog(
    building: BuildingEntity?,
    units: List<UnitEntity>,
    relay: StoreAndForwardRelay,
    onDismiss: () -> Unit,
    onLogResidentEntry: (unitNumber: Int, residentName: String) -> Unit,
    onLogVisitorEntry: (unitNumber: Int, visitorName: String, passCode: String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted -> hasCameraPermission = isGranted }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    var isFlashlightOn by remember { mutableStateOf(false) }
    var useFrontCamera by remember { mutableStateOf(false) }
    var cameraControl by remember { mutableStateOf<CameraControl?>(null) }

    var scannedRawCode by remember { mutableStateOf<String?>(null) }
    var verificationResult by remember { mutableStateOf<ScannedAccessVerificationResult?>(null) }
    var manualInputCode by remember { mutableStateOf("") }
    var isManualInputExpanded by remember { mutableStateOf(false) }
    var entryLoggedSuccessMessage by remember { mutableStateOf<String?>(null) }

    fun processScannedQr(rawText: String) {
        val trimmed = rawText.trim()
        scannedRawCode = trimmed

        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(120, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(120)
            }
        } catch (_: Exception) {}

        verificationResult = when {
            trimmed.startsWith("RESIDENT_ACCESS") -> {
                val residentData = relay.parseResidentAccessQr(trimmed)
                if (residentData.isValid) {
                    val matchedUnit = units.find { it.unitNumber == residentData.unitNumber }
                    ScannedAccessVerificationResult.ResidentVerified(residentData, matchedUnit)
                } else {
                    ScannedAccessVerificationResult.InvalidCode(
                        trimmed,
                        residentData.errorMessage ?: "کد شناسایی ساکن نامعتبر است."
                    )
                }
            }
            trimmed.startsWith("VISITOR_PASS") -> {
                val visitorData = relay.parseVisitorPassQr(trimmed)
                val matchedUnit = units.find { it.unitNumber == visitorData.unitNumber }
                if (visitorData.isValid) {
                    ScannedAccessVerificationResult.VisitorVerified(visitorData, matchedUnit)
                } else {
                    ScannedAccessVerificationResult.InvalidCode(
                        trimmed,
                        visitorData.errorMessage ?: "کد تردد مراجع نامعتبر یا منقضی است."
                    )
                }
            }
            trimmed.startsWith("BUILDING_INVITE") -> {
                val invite = relay.parseInvitationQr(trimmed)
                ScannedAccessVerificationResult.BuildingInviteVerified(
                    buildingName = invite.buildingName,
                    token = invite.securityToken,
                    isExpired = invite.isExpired
                )
            }
            else -> ScannedAccessVerificationResult.InvalidCode(
                trimmed,
                "فرمت بارکد شناسایی مربوط به سیستم مدیریت این ساختمان نیست."
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.fillMaxWidth(0.98f).testTag("manager_access_scanner_dialog"),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(36.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.QrCodeScanner,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column {
                        Text(text = "اسکنر دوربین اعتبارسنجی ورود", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(text = "احراز هویت ساکنان و مراجعان با QR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "بستن")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (verificationResult == null) {
                    if (hasCameraPermission) {
                        ManagerCameraPreviewBox(
                            lifecycleOwner = lifecycleOwner,
                            useFrontCamera = useFrontCamera,
                            isFlashlightOn = isFlashlightOn,
                            onToggleFlashlight = {
                                isFlashlightOn = !isFlashlightOn
                                cameraControl?.enableTorch(isFlashlightOn)
                            },
                            onToggleCameraFacing = { useFrontCamera = !useFrontCamera },
                            onCameraControlReady = { cameraControl = it },
                            onQrDetected = { scannedText -> if (verificationResult == null) processScannedQr(scannedText) }
                        )
                    } else {
                        ManagerCameraPermissionCard(onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) })
                    }

                    OutlinedButton(
                        onClick = { isManualInputExpanded = !isManualInputExpanded },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(if (isManualInputExpanded) "بستن کادر ورود دستی" else "ورود یا پیست دستی متن بارکد", fontSize = 11.sp)
                    }

                    if (isManualInputExpanded) {
                        OutlinedTextField(
                            value = manualInputCode,
                            onValueChange = { manualInputCode = it },
                            label = { Text("متن بارکد QR") },
                            placeholder = { Text("RESIDENT_ACCESS|... یا VISITOR_PASS|...") },
                            modifier = Modifier.fillMaxWidth().testTag("test_input_qr_code")
                        )
                        Button(
                            onClick = { if (manualInputCode.isNotBlank()) processScannedQr(manualInputCode) },
                            enabled = manualInputCode.isNotBlank(),
                            modifier = Modifier.fillMaxWidth().testTag("btn_submit_manual_qr"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("بررسی و استعلام کد")
                        }
                    }
                } else {
                    ScannedVerificationResultCard(
                        result = verificationResult!!,
                        entryLoggedSuccessMessage = entryLoggedSuccessMessage,
                        onLogResidentEntry = { unitNumber, residentName ->
                            onLogResidentEntry(unitNumber, residentName)
                            entryLoggedSuccessMessage = "ورود ساکن واحد $unitNumber با موفقیت در ترددها ثبت شد."
                        },
                        onLogVisitorEntry = { unitNumber, visitorName, passCode ->
                            onLogVisitorEntry(unitNumber, visitorName, passCode)
                            entryLoggedSuccessMessage = "ورود مراجع ($visitorName) به واحد $unitNumber ثبت شد."
                        }
                    )

                    OutlinedButton(
                        onClick = {
                            verificationResult = null
                            scannedRawCode = null
                            entryLoggedSuccessMessage = null
                        },
                        modifier = Modifier.fillMaxWidth().testTag("btn_scan_again"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("اسکن بارکد دیگر")
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, shape = RoundedCornerShape(10.dp)) {
                Text("بستن اسکنر")
            }
        }
    )
}
