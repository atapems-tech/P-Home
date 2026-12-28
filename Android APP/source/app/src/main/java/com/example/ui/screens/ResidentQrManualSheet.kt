package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScannedQrResultSheet(
    payload: String,
    building: BuildingEntity?,
    units: List<UnitEntity>,
    relay: StoreAndForwardRelay,
    onRescan: () -> Unit,
    onConfirm: (qr: String, unitNumber: Int, residentName: String, phone: String) -> Unit
) {
    val parsedData: QrInvitationData = remember(payload, building?.activeQrPayload) {
        relay.parseInvitationQr(payload, building?.activeQrPayload)
    }
    val expectedBuildingId = building?.id
    val isBuildingMatch = parsedData.isValid && (expectedBuildingId.isNullOrBlank() || parsedData.buildingId.isBlank() || parsedData.buildingId == expectedBuildingId)

    var unitNumberText by remember { mutableStateOf("") }
    var residentName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var selectedUnitDropdownExpanded by remember { mutableStateOf(false) }

    fun onSelectExistingUnit(unit: UnitEntity) {
        unitNumberText = unit.unitNumber.toString()
        residentName = unit.residentName
        phone = unit.residentPhone
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable(onClick = {})
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .testTag("scanned_qr_result_card")
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            shape = CircleShape,
                            color = if (parsedData.isValid && isBuildingMatch) StatusSuccessContainer else StatusErrorContainer,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (parsedData.isValid && isBuildingMatch) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (parsedData.isValid && isBuildingMatch) OnStatusSuccessContainer else OnStatusErrorContainer,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }

                        Column {
                            Text(
                                text = if (parsedData.isValid && isBuildingMatch) "کد QR مدیر تأیید شد" else "خطا در تأیید کد QR",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (parsedData.isValid) "دعوتنامه معتبر ۲۴ ساعته" else "کد منقضی شده یا نامعتبر",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(onClick = onRescan) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = "اسکن مجدد", tint = MaterialTheme.colorScheme.primary)
                    }
                }

                if (!parsedData.isValid) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StatusErrorContainer.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, StatusError.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = parsedData.errorMessage ?: "فرمت کد QR اسکن شده معتبر نمی‌باشد.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = OnStatusErrorContainer,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "لطفاً مطمئن شوید کد اسکن شده، همان کد QR تولید شده در بخش مدیریت همین ساختمان است.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Button(
                        onClick = onRescan,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("btn_rescan_invalid_qr"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(imageVector = Icons.Default.QrCodeScanner, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("اسکن مجدد کد دیگر")
                    }
                } else if (!isBuildingMatch) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StatusWarningContainer.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "این کد متعلق به مجتمع دیگری است!",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = OnStatusWarningContainer
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "کد اسکن شده برای «${parsedData.buildingName}» با شناسه ${parsedData.buildingId} است؛ در حالی که شما در مجتمع «${building?.name ?: "فعلی"}» هستید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Button(onClick = onRescan, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(12.dp)) {
                        Text("اسکن مجدد")
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Apartment, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "مجتمع: ${parsedData.buildingName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Timer, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = parsedData.remainingTimeFormatted(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusSuccess,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Text(
                        text = "مشخصات واحد خود را جهت تکمیل ورود ثبت کنید:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (units.isNotEmpty()) {
                        ExposedDropdownMenuBox(
                            expanded = selectedUnitDropdownExpanded,
                            onExpandedChange = { selectedUnitDropdownExpanded = !selectedUnitDropdownExpanded },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = if (unitNumberText.isNotEmpty()) "واحد $unitNumberText${if (residentName.isNotEmpty()) " ($residentName)" else ""}" else "انتخاب از لیست واحدهای موجود",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("انتخاب سریع واحد") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = selectedUnitDropdownExpanded) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = selectedUnitDropdownExpanded,
                                onDismissRequest = { selectedUnitDropdownExpanded = false }
                            ) {
                                units.forEach { unit ->
                                    DropdownMenuItem(
                                        text = { Text("واحد ${unit.unitNumber} - ${unit.residentName}") },
                                        onClick = {
                                            onSelectExistingUnit(unit)
                                            selectedUnitDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = unitNumberText,
                        onValueChange = { unitNumberText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("شماره واحد *") },
                        placeholder = { Text("مثال: 4") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("scanned_result_unit_input")
                    )

                    OutlinedTextField(
                        value = residentName,
                        onValueChange = { residentName = it },
                        label = { Text("نام و نام خانوادگی ساکن *") },
                        placeholder = { Text("مثال: نیما شریفی") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("scanned_result_name_input")
                    )

                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("شماره تماس (اختیاری)") },
                        placeholder = { Text("09xxxxxxxxx") },
                        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    val unitNum = unitNumberText.toIntOrNull() ?: 0
                    val isReadyToSubmit = unitNum > 0 && residentName.trim().isNotBlank()

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = onRescan, modifier = Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(12.dp)) {
                            Text("اسکن مجدد")
                        }
                        Button(
                            onClick = { if (isReadyToSubmit) onConfirm(payload, unitNum, residentName.trim(), phone.trim()) },
                            enabled = isReadyToSubmit,
                            modifier = Modifier.weight(1.5f).height(50.dp).testTag("scanned_result_submit_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("تأیید و فعال‌سازی")
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ManualQrInputDialog(
    building: BuildingEntity?,
    units: List<UnitEntity>,
    relay: StoreAndForwardRelay,
    onLookupCloudInvite: ((String, (CloudInviteResolutionResult) -> Unit) -> Unit)? = null,
    onDismiss: () -> Unit,
    onSubmit: (qr: String, unitNumber: Int, residentName: String, phone: String) -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    var qrContent by remember { mutableStateOf("") }
    var unitNumberText by remember { mutableStateOf("") }
    var residentName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var cloudResolved by remember { mutableStateOf<QrInvitationData?>(null) }
    var isLookingUpCloud by remember { mutableStateOf(false) }
    var cloudError by remember { mutableStateOf<String?>(null) }

    val localParsed = remember(qrContent, building?.activeQrPayload) {
        if (qrContent.isNotBlank()) relay.parseInvitationQr(qrContent, building?.activeQrPayload) else null
    }
    LaunchedEffect(qrContent, building?.activeQrPayload) {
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
                Icon(Icons.Default.ContentPaste, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(text = "ورود دستی با لینک یا کد دعوت", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "لینک دعوت، کد دعوت (PARMIS-...) یا متن QR دریافتی از مدیر را در کادر زیر قرار دهید:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = qrContent,
                    onValueChange = { qrContent = it },
                    label = { Text("لینک دعوت، کد دعوت یا متن QR *") },
                    placeholder = { Text("https://... یا PARMIS-...") },
                    trailingIcon = {
                        IconButton(onClick = {
                            clipboardManager.getText()?.text?.takeIf { it.isNotBlank() }?.let { qrContent = it }
                        }) {
                            Icon(imageVector = Icons.Default.ContentCopy, contentDescription = "الصاق از حافظه")
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("manual_qr_input_field")
                )

                if (isLookingUpCloud) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text("در حال استعلام کد دعوت از سرور...", style = MaterialTheme.typography.labelSmall)
                    }
                } else parsedData?.let { data ->
                    when {
                        !data.isValid -> Text(text = cloudError ?: data.errorMessage ?: "کد نامعتبر است.", color = StatusError, style = MaterialTheme.typography.bodySmall)
                        !isBuildingMatch -> Text(text = "شناسه ساختمان (${data.buildingId}) با این مجتمع یکسان نیست.", color = StatusWarning, style = MaterialTheme.typography.bodySmall)
                        else -> Text(text = "✓ تأیید شد: مجتمع ${data.buildingName} (${data.remainingTimeFormatted()})", color = StatusSuccess, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedTextField(
                    value = unitNumberText,
                    onValueChange = { unitNumberText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("شماره واحد شما *") },
                    placeholder = { Text("مثال: 2") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("manual_unit_input")
                )

                OutlinedTextField(
                    value = residentName,
                    onValueChange = { residentName = it },
                    label = { Text("نام و نام خانوادگی ساکن *") },
                    placeholder = { Text("مثال: سهراب حسینی") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("manual_name_input")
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
                modifier = Modifier.testTag("manual_submit_button")
            ) {
                Text("تأیید و فعال‌سازی")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}
