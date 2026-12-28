package com.example.ui.components

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.UnitEntity
import com.example.data.model.VisitorLogEntity
import com.example.ui.theme.BrandPrimary
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.util.rememberQrBitmap
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VisitorPassQrFormContent(
    visitorName: String,
    onVisitorNameChange: (String) -> Unit,
    selectedUnitNumber: Int,
    onSelectUnit: (Int) -> Unit,
    targetUnit: UnitEntity?,
    allUnits: List<UnitEntity>,
    visitPurpose: String,
    onVisitPurposeChange: (String) -> Unit,
    validHours: Int,
    onValidHoursChange: (Int) -> Unit,
    visitorPhone: String,
    onVisitorPhoneChange: (String) -> Unit,
    vehiclePlate: String,
    onVehiclePlateChange: (String) -> Unit,
    notes: String,
    onNotesChange: (String) -> Unit
) {
    var unitDropdownExpanded by remember { mutableStateOf(false) }

    val purposes = listOf(
        "GUEST" to "مهمان",
        "DELIVERY" to "پیک و مرسوله",
        "SERVICE" to "خدمات فنی و تعمیرات",
        "INSPECTION" to "بازرسی / مأمور",
        "OTHER" to "سایر مراجعات"
    )
    val hourOptions = listOf(
        2 to "۲ ساعت (سریع)",
        6 to "۶ ساعت",
        12 to "۱۲ ساعت (نیم‌روز)",
        24 to "۲۴ ساعت (۱ روز)"
    )

    Text(
        text = "مشخصات مهمان یا مراجع را وارد فرمایید تا کد تردد یکتا و تصویر QR آنی صادر گردد:",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    OutlinedTextField(
        value = visitorName,
        onValueChange = onVisitorNameChange,
        label = { Text("نام و نام خانوادگی مراجع *") },
        placeholder = { Text("مثال: مهدی رضایی") },
        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
        modifier = Modifier.fillMaxWidth().testTag("visitor_name_input")
    )

    ExposedDropdownMenuBox(
        expanded = unitDropdownExpanded,
        onExpandedChange = { if (allUnits.isNotEmpty()) unitDropdownExpanded = !unitDropdownExpanded },
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = if (selectedUnitNumber > 0) {
                "واحد $selectedUnitNumber (${targetUnit?.residentName?.ifBlank { "ساکن" } ?: "ساکن"})"
            } else {
                "هنوز واحدی ثبت نشده است"
            },
            onValueChange = {},
            readOnly = true,
            enabled = allUnits.isNotEmpty(),
            label = { Text("واحد میزبان *") },
            leadingIcon = { Icon(Icons.Default.Apartment, contentDescription = null) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = unitDropdownExpanded) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth().testTag("visitor_unit_dropdown")
        )
        ExposedDropdownMenu(
            expanded = unitDropdownExpanded,
            onDismissRequest = { unitDropdownExpanded = false }
        ) {
            allUnits.forEach { unit ->
                DropdownMenuItem(
                    text = { Text("واحد ${unit.unitNumber} - ${unit.residentName.ifBlank { "بدون نام" }}") },
                    onClick = {
                        onSelectUnit(unit.unitNumber)
                        unitDropdownExpanded = false
                    }
                )
            }
        }
    }

    Text(text = "علت مراجعه:", style = MaterialTheme.typography.labelMedium)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        purposes.take(3).forEach { (key, label) ->
            FilterChip(
                selected = visitPurpose == key,
                onClick = { onVisitPurposeChange(key) },
                label = { Text(label, fontSize = 11.sp) },
                modifier = Modifier.testTag("purpose_chip_$key")
            )
        }
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        purposes.drop(3).forEach { (key, label) ->
            FilterChip(
                selected = visitPurpose == key,
                onClick = { onVisitPurposeChange(key) },
                label = { Text(label, fontSize = 11.sp) }
            )
        }
    }

    Text(text = "مهلت اعتبار مجوز ورود:", style = MaterialTheme.typography.labelMedium)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        hourOptions.take(2).forEach { (hours, label) ->
            FilterChip(
                selected = validHours == hours,
                onClick = { onValidHoursChange(hours) },
                label = { Text(label, fontSize = 11.sp) },
                modifier = Modifier.testTag("validity_hours_$hours")
            )
        }
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        hourOptions.drop(2).forEach { (hours, label) ->
            FilterChip(
                selected = validHours == hours,
                onClick = { onValidHoursChange(hours) },
                label = { Text(label, fontSize = 11.sp) }
            )
        }
    }

    OutlinedTextField(
        value = visitorPhone,
        onValueChange = onVisitorPhoneChange,
        label = { Text("شماره همراه مراجع (اختیاری)") },
        placeholder = { Text("09xxxxxxxxx") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
        modifier = Modifier.fillMaxWidth()
    )

    OutlinedTextField(
        value = vehiclePlate,
        onValueChange = onVehiclePlateChange,
        label = { Text("پلاک خودرو / موتور (اختیاری)") },
        placeholder = { Text("مثال: ۲۲ب۳۴۵-ایران۱۱") },
        leadingIcon = { Icon(Icons.Default.DirectionsCar, contentDescription = null) },
        modifier = Modifier.fillMaxWidth()
    )

    OutlinedTextField(
        value = notes,
        onValueChange = onNotesChange,
        label = { Text("یادداشت برای نگهبانی و لابی") },
        placeholder = { Text("مثال: هماهنگ شده برای پارکینگ شماره ۲") },
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
internal fun VisitorPassGeneratedContent(
    log: VisitorLogEntity,
    payload: String,
    buildingName: String,
    validHours: Int
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val validUntilTime = log.entryTimestamp + (validHours * 60 * 60 * 1000L)
    val formattedExpiry = SimpleDateFormat("HH:mm - yyyy/MM/dd", Locale.getDefault()).format(Date(validUntilTime))

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = StatusSuccessContainer.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, StatusSuccess.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = OnStatusSuccessContainer, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = "مجوز تردد یکتا با موفقیت صادر گردید",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = OnStatusSuccessContainer
                )
                Text(
                    text = "مراجع با ارائه این کد QR یا شناسه متنی می‌تواند از گیت تردد عبور کند.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }

    // Intentional pure white QR quiet zone so scanners read it cleanly in both light/dark mode
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(2.dp, BrandPrimary.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "مجوز تردد $buildingName",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = BrandPrimary
            )

            val qrBitmap = rememberQrBitmap(content = payload, sizePx = 512, isExpired = false)
            Box(
                modifier = Modifier
                    .size(210.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White)
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                if (qrBitmap != null) {
                    Image(bitmap = qrBitmap.asImageBitmap(), contentDescription = "کد QR تردد مراجع", modifier = Modifier.fillMaxSize())
                } else {
                    CircularProgressIndicator(modifier = Modifier.size(32.dp))
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "کد تردد: ",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = log.visitorPassCode,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PassDetailLine("نام مراجع:", log.visitorName)
                PassDetailLine("مقصد:", "واحد ${log.unitNumber} (${log.hostResidentName})")
                PassDetailLine("علت مراجعه:", log.getPurposePersian())
                PassDetailLine("مهلت اعتبار:", "$validHours ساعت (تا $formattedExpiry)", StatusSuccess)
            }
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = { clipboardManager.setText(AnnotatedString(log.visitorPassCode)) },
            modifier = Modifier.weight(1f).testTag("btn_copy_visitor_pass_code")
        ) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("کپی کد تردد", fontSize = 12.sp)
        }

        Button(
            onClick = {
                val shareText = "سلام ${log.visitorName} عزیز،\n" +
                    "مجوز ورود شما به $buildingName واحد ${log.unitNumber} صادر شد.\n" +
                    "کد تردد شما: ${log.visitorPassCode}\n" +
                    "مهلت اعتبار: $validHours ساعت (تا $formattedExpiry)\n" +
                    "جهت ورود سریع، این کد یا پیام را به نگهبانی لابی ارائه فرمایید."
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "مجوز ورود به $buildingName")
                    putExtra(Intent.EXTRA_TEXT, shareText)
                }
                context.startActivity(Intent.createChooser(intent, "ارسال مجوز تردد به مهمان"))
            },
            modifier = Modifier.weight(1f).testTag("btn_share_visitor_pass")
        ) {
            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("ارسال به مهمان", fontSize = 12.sp)
        }
    }
}

@Composable
private fun PassDetailLine(label: String, value: String, valueColor: Color = MaterialTheme.colorScheme.onSurface) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = valueColor)
    }
}
