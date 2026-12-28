package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.BuildingEntity
import com.example.data.model.UnitEntity
import com.example.data.sync.CloudInviteResolutionResult
import com.example.data.sync.QrInvitationData
import com.example.data.sync.StoreAndForwardRelay
import kotlinx.coroutines.delay
import java.util.Locale
import com.example.ui.theme.OnStatusErrorContainer
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer

@Composable
fun ResidentFirstLoginQrDialog(
    building: BuildingEntity?,
    units: List<UnitEntity>,
    initialInviteInput: String = "",
    activeInviteHint: String? = building?.activeQrPayload,
    onOpenCameraScanner: (() -> Unit)? = null,
    onLookupCloudInvite: ((String, (CloudInviteResolutionResult) -> Unit) -> Unit)? = null,
    onDismiss: () -> Unit,
    onSubmit: (qrContent: String, unitNumber: Int, residentName: String, phone: String) -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    val relay = remember { StoreAndForwardRelay() }

    var qrContent by remember(initialInviteInput) { mutableStateOf(initialInviteInput) }
    var unitNumberText by remember { mutableStateOf("") }
    var residentName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var cloudResolved by remember { mutableStateOf<QrInvitationData?>(null) }
    var isLookingUpCloud by remember { mutableStateOf(false) }
    var cloudError by remember { mutableStateOf<String?>(null) }

    val localParsed = remember(qrContent, activeInviteHint) {
        if (qrContent.isNotBlank()) relay.parseInvitationQr(qrContent, activeInviteHint) else null
    }
    LaunchedEffect(qrContent, activeInviteHint) {
        cloudResolved = null
        cloudError = null
        val trimmed = qrContent.trim()
        if (localParsed != null && !localParsed.isValid && trimmed.uppercase(Locale.US).startsWith("PARMIS-") && onLookupCloudInvite != null) {
            delay(350L)
            isLookingUpCloud = true
            onLookupCloudInvite(trimmed) { res ->
                isLookingUpCloud = false
                if (res.found && res.invitation != null) {
                    cloudResolved = res.invitation
                    cloudError = null
                } else {
                    cloudError = res.errorMessage
                }
            }
        } else {
            isLookingUpCloud = false
        }
    }
    val parsedData = cloudResolved ?: localParsed
    val expectedBuildingId = building?.id
    val isBuildingMatch = parsedData != null && (expectedBuildingId.isNullOrBlank() || parsedData.buildingId.isBlank() || parsedData.buildingId == expectedBuildingId)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.QrCode2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(text = "ورود ساکن با لینک یا کد دعوت", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "لینک دعوت، کد دعوت (PARMIS-...) یا متن QR دریافتی از مدیر ساختمان را وارد کنید تا واحد شما به همین مجتمع متصل شود:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = qrContent,
                    onValueChange = { qrContent = it },
                    label = { Text("لینک دعوت، کد دعوت یا متن QR *") },
                    placeholder = { Text("https://... یا PARMIS-...") },
                    maxLines = 3,
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                clipboardManager.getText()?.text?.takeIf { it.isNotBlank() }?.let { qrContent = it }
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = "الصاق از کلیپ‌بورد")
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("resident_first_login_qr_input")
                )

                if (onOpenCameraScanner != null) {
                    OutlinedButton(
                        onClick = onOpenCameraScanner,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_open_camera_from_join")
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("اسکن کد QR با دوربین")
                    }
                }

                if (isLookingUpCloud) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text("در حال استعلام کد دعوت از سرور...", style = MaterialTheme.typography.labelSmall)
                    }
                } else parsedData?.let { data ->
                    if (!data.isValid) {
                        QrInlineBanner(
                            containerColor = StatusErrorContainer.copy(alpha = 0.7f),
                            borderColor = StatusError.copy(alpha = 0.4f),
                            tint = OnStatusErrorContainer,
                            icon = Icons.Default.ReportProblem,
                            title = cloudError ?: data.errorMessage ?: "کد یا لینک دعوت نامعتبر است.",
                            subtitle = null
                        )
                    } else if (!isBuildingMatch) {
                        QrInlineBanner(
                            containerColor = StatusWarningContainer.copy(alpha = 0.75f),
                            borderColor = StatusWarning.copy(alpha = 0.5f),
                            tint = OnStatusWarningContainer,
                            icon = Icons.Default.ReportProblem,
                            title = "این دعوت‌نامه متعلق به مجتمع دیگری (${data.buildingId}) است.",
                            subtitle = "ساختمان فعلی: ${building?.name?.ifBlank { expectedBuildingId.orEmpty() } ?: expectedBuildingId.orEmpty()}"
                        )
                    } else {
                        QrInlineBanner(
                            containerColor = StatusSuccessContainer.copy(alpha = 0.7f),
                            borderColor = StatusSuccess.copy(alpha = 0.4f),
                            tint = OnStatusSuccessContainer,
                            icon = Icons.Default.CheckCircle,
                            title = "دعوت‌نامه تأیید شد: ${data.buildingName}",
                            subtitle = buildString {
                                if (data.inviteCode.isNotBlank()) append("کد: ${data.inviteCode} • ")
                                append(data.remainingTimeFormatted())
                            }
                        )
                    }
                }

                OutlinedTextField(
                    value = unitNumberText,
                    onValueChange = { unitNumberText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("شماره واحد شما *") },
                    placeholder = { Text("مثال: 3") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("resident_first_login_unit_number")
                )

                OutlinedTextField(
                    value = residentName,
                    onValueChange = { residentName = it },
                    label = { Text("نام و نام خانوادگی ساکن *") },
                    placeholder = { Text("مثال: سهراب حسینی") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("resident_first_login_name")
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("شماره تماس") },
                    placeholder = { Text("09xxxxxxxxx") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val unitNum = unitNumberText.toIntOrNull() ?: 0
            val isReady = parsedData != null && parsedData.isValid && isBuildingMatch && unitNum > 0 && residentName.isNotBlank()
            val payloadToSubmit = parsedData?.rawPayload?.takeIf { it.isNotBlank() } ?: qrContent.trim()
            Button(
                onClick = { if (isReady) onSubmit(payloadToSubmit, unitNum, residentName.trim(), phone.trim()) },
                enabled = isReady,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("resident_first_login_submit_button")
            ) {
                Text("تأیید و پیوستن به ساختمان")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("انصراف")
            }
        }
    )
}

@Composable
fun QrJoinBuildingDialog(
    defaultQrPayload: String,
    building: BuildingEntity? = null,
    activeInviteHint: String? = building?.activeQrPayload,
    onLookupCloudInvite: ((String, (CloudInviteResolutionResult) -> Unit) -> Unit)? = null,
    onDismiss: () -> Unit,
    onSubmit: (qrContent: String, unitNumber: Int, residentName: String, phone: String) -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    val relay = remember { StoreAndForwardRelay() }
    var qrContent by remember(defaultQrPayload) { mutableStateOf(defaultQrPayload) }
    var unitNumberText by remember { mutableStateOf("") }
    var residentName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var cloudResolved by remember { mutableStateOf<QrInvitationData?>(null) }
    var isLookingUpCloud by remember { mutableStateOf(false) }
    var cloudError by remember { mutableStateOf<String?>(null) }

    val localParsed = remember(qrContent, activeInviteHint) {
        if (qrContent.isNotBlank()) relay.parseInvitationQr(qrContent, activeInviteHint) else null
    }
    LaunchedEffect(qrContent, activeInviteHint) {
        cloudResolved = null
        cloudError = null
        val trimmed = qrContent.trim()
        if (localParsed != null && !localParsed.isValid && trimmed.uppercase(Locale.US).startsWith("PARMIS-") && onLookupCloudInvite != null) {
            delay(350L)
            isLookingUpCloud = true
            onLookupCloudInvite(trimmed) { res ->
                isLookingUpCloud = false
                if (res.found && res.invitation != null) {
                    cloudResolved = res.invitation
                    cloudError = null
                } else {
                    cloudError = res.errorMessage
                }
            }
        } else {
            isLookingUpCloud = false
        }
    }
    val parsedData = cloudResolved ?: localParsed
    val expectedBuildingId = building?.id
    val isBuildingMatch = parsedData != null && (expectedBuildingId.isNullOrBlank() || parsedData.buildingId.isBlank() || parsedData.buildingId == expectedBuildingId)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "پیوستن به ساختمان با لینک یا کد دعوت", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "لینک دعوت، کد دعوت یا متن QR دریافت شده از مدیر را وارد کنید و مشخصات واحد خود را ثبت نمایید:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = qrContent,
                    onValueChange = { qrContent = it },
                    label = { Text("لینک دعوت، کد دعوت یا متن QR *") },
                    maxLines = 3,
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                clipboardManager.getText()?.text?.takeIf { it.isNotBlank() }?.let { qrContent = it }
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = "الصاق از کلیپ‌بورد")
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("qr_join_input")
                )

                if (isLookingUpCloud) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text("در حال استعلام کد دعوت از سرور...", style = MaterialTheme.typography.labelSmall)
                    }
                } else parsedData?.let { data ->
                    when {
                        !data.isValid -> QrInlineBanner(
                            containerColor = StatusErrorContainer.copy(alpha = 0.7f),
                            borderColor = StatusError.copy(alpha = 0.4f),
                            tint = OnStatusErrorContainer,
                            icon = Icons.Default.ReportProblem,
                            title = cloudError ?: data.errorMessage ?: "کد دعوت نامعتبر است.",
                            subtitle = null
                        )
                        !isBuildingMatch -> QrInlineBanner(
                            containerColor = StatusWarningContainer.copy(alpha = 0.75f),
                            borderColor = StatusWarning.copy(alpha = 0.5f),
                            tint = OnStatusWarningContainer,
                            icon = Icons.Default.ReportProblem,
                            title = "این دعوت‌نامه برای ساختمان دیگری (${data.buildingId}) است.",
                            subtitle = null
                        )
                        else -> QrInlineBanner(
                            containerColor = StatusSuccessContainer.copy(alpha = 0.7f),
                            borderColor = StatusSuccess.copy(alpha = 0.4f),
                            tint = OnStatusSuccessContainer,
                            icon = Icons.Default.CheckCircle,
                            title = "تأیید شد: ${data.buildingName}",
                            subtitle = data.remainingTimeFormatted()
                        )
                    }
                }

                OutlinedTextField(
                    value = unitNumberText,
                    onValueChange = { unitNumberText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("شماره واحد شما *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    placeholder = { Text("مثال: 4") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("join_unit_number_input")
                )
                OutlinedTextField(
                    value = residentName,
                    onValueChange = { residentName = it },
                    label = { Text("نام و نام خانوادگی ساکن *") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("شماره تماس") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val unitNum = unitNumberText.toIntOrNull() ?: 0
            val isReady = parsedData != null && parsedData.isValid && isBuildingMatch && unitNum > 0 && residentName.isNotBlank()
            val payloadToSubmit = parsedData?.rawPayload?.takeIf { it.isNotBlank() } ?: qrContent.trim()
            Button(
                onClick = { if (isReady) onSubmit(payloadToSubmit, unitNum, residentName.trim(), phone.trim()) },
                enabled = isReady,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("submit_join_button")
            ) {
                Text("ارسال درخواست و اتصال")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("انصراف")
            }
        }
    )
}
