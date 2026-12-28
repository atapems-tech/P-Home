package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.UnitEntity
import com.example.data.model.VisitorLogEntity
import com.example.ui.theme.BrandPrimary
import com.example.ui.theme.StatusSuccess

@Composable
fun VisitorPassQrDialog(
    currentUnit: UnitEntity?,
    allUnits: List<UnitEntity>,
    buildingName: String = "",
    buildingId: String = "",
    onDismiss: () -> Unit,
    onGeneratePass: (
        unitNumber: Int,
        visitorName: String,
        visitorPhone: String,
        vehiclePlate: String,
        visitPurpose: String,
        validHours: Int,
        notes: String,
        onGenerated: (VisitorLogEntity, String) -> Unit
    ) -> Unit
) {
    var visitorName by remember { mutableStateOf("") }
    var visitorPhone by remember { mutableStateOf("") }
    var vehiclePlate by remember { mutableStateOf("") }
    var selectedUnitNumber by remember(currentUnit, allUnits) {
        mutableIntStateOf(currentUnit?.unitNumber ?: allUnits.firstOrNull()?.unitNumber ?: 0)
    }
    var visitPurpose by remember { mutableStateOf("GUEST") }
    var validHours by remember { mutableIntStateOf(12) }
    var notes by remember { mutableStateOf("") }

    var generatedLog by remember { mutableStateOf<VisitorLogEntity?>(null) }
    var generatedQrPayload by remember { mutableStateOf<String?>(null) }
    var isGenerating by remember { mutableStateOf(false) }

    val targetUnit = allUnits.find { it.unitNumber == selectedUnitNumber } ?: currentUnit

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.fillMaxWidth(0.96f),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.QrCode2, contentDescription = null, tint = BrandPrimary, modifier = Modifier.size(26.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(text = "صدور مجوز ورود مراجع (QR Code)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(text = "تولید کد تردد یکتا با موتور ZXing جهت ورود به ساختمان", style = MaterialTheme.typography.labelSmall, color = StatusSuccess)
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
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (generatedLog == null) {
                    VisitorPassQrFormContent(
                        visitorName = visitorName,
                        onVisitorNameChange = { visitorName = it },
                        selectedUnitNumber = selectedUnitNumber,
                        onSelectUnit = { selectedUnitNumber = it },
                        targetUnit = targetUnit,
                        allUnits = allUnits,
                        visitPurpose = visitPurpose,
                        onVisitPurposeChange = { visitPurpose = it },
                        validHours = validHours,
                        onValidHoursChange = { validHours = it },
                        visitorPhone = visitorPhone,
                        onVisitorPhoneChange = { visitorPhone = it },
                        vehiclePlate = vehiclePlate,
                        onVehiclePlateChange = { vehiclePlate = it },
                        notes = notes,
                        onNotesChange = { notes = it }
                    )
                } else {
                    VisitorPassGeneratedContent(
                        log = generatedLog!!,
                        payload = generatedQrPayload ?: "",
                        buildingName = buildingName,
                        validHours = validHours
                    )
                }
            }
        },
        confirmButton = {
            if (generatedLog == null) {
                val canSubmit = visitorName.trim().isNotBlank() &&
                    selectedUnitNumber > 0 &&
                    buildingId.isNotBlank() &&
                    !isGenerating
                Button(
                    onClick = {
                        if (canSubmit) {
                            isGenerating = true
                            onGeneratePass(
                                selectedUnitNumber,
                                visitorName.trim(),
                                visitorPhone.trim(),
                                vehiclePlate.trim(),
                                visitPurpose,
                                validHours,
                                notes.trim()
                            ) { logEntity, qrStr ->
                                isGenerating = false
                                generatedLog = logEntity
                                generatedQrPayload = qrStr
                            }
                        }
                    },
                    enabled = canSubmit,
                    modifier = Modifier.testTag("btn_confirm_generate_visitor_qr")
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("در حال تولید QR...")
                    } else {
                        Icon(Icons.Default.QrCode, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("تولید مجوز ورود با QR")
                    }
                }
            } else {
                Button(
                    onClick = {
                        generatedLog = null
                        generatedQrPayload = null
                        visitorName = ""
                        visitorPhone = ""
                        vehiclePlate = ""
                        notes = ""
                    }
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("صدور مجوز جدید")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("بستن") }
        }
    )
}
