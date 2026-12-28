package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.SquareFoot
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.util.PersianDateUtil

data class BulkUnitSpec(
    val unitNumber: Int,
    val floorNumber: Int,
    val areaSqm: Double,
    val personCount: Int,
    val parkingCount: Int
)

/**
 * ابزار ساخت گروهی همه واحدهای یک برج یا ساختمان در یک مرحله.
 * پشتیبانی از شماره‌گذاری پشت‌سرهم (۱، ۲، ۳...) یا طبقه‌ای (۱۰۱، ۱۰۲، ۲۰۱...).
 */
@Composable
fun BulkAddUnitsDialog(
    existingUnitNumbers: Set<Int>,
    defaultFloors: Int = 5,
    defaultUnitsPerFloor: Int = 2,
    onDismiss: () -> Unit,
    onConfirm: (List<BulkUnitSpec>) -> Unit
) {
    var floorsText by remember { mutableStateOf(defaultFloors.coerceIn(1, 40).toString()) }
    var unitsPerFloorText by remember { mutableStateOf(defaultUnitsPerFloor.coerceIn(1, 20).toString()) }
    var startFloorText by remember { mutableStateOf("1") }
    var floorBasedNumbering by remember { mutableStateOf(false) }
    var startUnitText by remember {
        mutableStateOf(((existingUnitNumbers.maxOrNull() ?: 0) + 1).toString())
    }
    var areaText by remember { mutableStateOf("90") }
    var personsText by remember { mutableStateOf("3") }
    var parkingText by remember { mutableStateOf("1") }

    val floors = (parseFormInt(floorsText) ?: 0).coerceIn(0, 40)
    val perFloor = (parseFormInt(unitsPerFloorText) ?: 0).coerceIn(0, 20)
    val startFloor = (parseFormInt(startFloorText) ?: 1).coerceIn(-2, 50)
    val startUnit = (parseFormInt(startUnitText) ?: 1).coerceAtLeast(1)
    val area = (parseFormDouble(areaText) ?: 0.0).coerceAtLeast(0.0)
    val persons = (parseFormInt(personsText) ?: 1).coerceIn(0, 20)
    val parking = (parseFormInt(parkingText) ?: 0).coerceIn(0, 10)

    val previewSpecs = remember(floors, perFloor, startFloor, startUnit, floorBasedNumbering, area, persons, parking, existingUnitNumbers) {
        if (floors <= 0 || perFloor <= 0 || area <= 0.0) {
            emptyList()
        } else {
            val generated = mutableListOf<BulkUnitSpec>()
            var seq = startUnit
            for (fIdx in 0 until floors) {
                val floor = startFloor + fIdx
                for (uIdx in 0 until perFloor) {
                    val number = if (floorBasedNumbering && floor >= 0) {
                        (floor * 100) + (uIdx + 1)
                    } else {
                        seq++
                    }
                    if (number !in existingUnitNumbers) {
                        generated.add(
                            BulkUnitSpec(
                                unitNumber = number,
                                floorNumber = floor,
                                areaSqm = area,
                                personCount = persons,
                                parkingCount = parking
                            )
                        )
                    }
                }
            }
            generated
        }
    }
    val totalRequested = floors * perFloor
    val skippedCount = (totalRequested - previewSpecs.size).coerceAtLeast(0)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 520.dp)
                .heightIn(max = 740.dp)
                .testTag("bulk_add_units_dialog"),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Text(
                        text = "ساخت خودکار واحدهای ساختمان",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "بستن")
                    }
                }

                HorizontalDivider()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = floorsText,
                            onValueChange = { floorsText = it },
                            label = { Text("تعداد طبقات") },
                            leadingIcon = { Icon(Icons.Default.Layers, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("bulk_floors_input")
                        )
                        OutlinedTextField(
                            value = unitsPerFloorText,
                            onValueChange = { unitsPerFloorText = it },
                            label = { Text("واحد در طبقه") },
                            leadingIcon = { Icon(Icons.Default.Apartment, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("bulk_units_per_floor_input")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !floorBasedNumbering,
                            onClick = { floorBasedNumbering = false },
                            label = { Text("پشت‌سرهم (۱، ۲...)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("bulk_mode_sequential")
                        )
                        FilterChip(
                            selected = floorBasedNumbering,
                            onClick = { floorBasedNumbering = true },
                            label = { Text("طبقه‌ای (۱۰۱، ۲۰۱...)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("bulk_mode_floor_based")
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = startFloorText,
                            onValueChange = { startFloorText = it },
                            label = { Text("شروع از طبقه") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("bulk_start_floor_input")
                        )
                        if (!floorBasedNumbering) {
                            OutlinedTextField(
                                value = startUnitText,
                                onValueChange = { startUnitText = it },
                                label = { Text("شروع از واحد") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("bulk_start_unit_input")
                            )
                        }
                    }

                    OutlinedTextField(
                        value = areaText,
                        onValueChange = { areaText = it },
                        label = { Text("متراژ پیش‌فرض (متر مربع)") },
                        leadingIcon = { Icon(Icons.Default.SquareFoot, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("bulk_area_input")
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = personsText,
                            onValueChange = { personsText = it },
                            label = { Text("نفرات پیش‌فرض") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = parkingText,
                            onValueChange = { parkingText = it },
                            label = { Text("پارکینگ پیش‌فرض") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth().testTag("bulk_preview_card")
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "${PersianDateUtil.formatInt(previewSpecs.size)} واحد جدید آماده ساخت",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            if (previewSpecs.isNotEmpty()) {
                                Text(
                                    text = "از واحد ${PersianDateUtil.formatInt(previewSpecs.first().unitNumber)} تا واحد ${PersianDateUtil.formatInt(previewSpecs.last().unitNumber)} (متراژ ${formatAreaDisplay(area)} متر)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            if (skippedCount > 0) {
                                Text(
                                    text = "${PersianDateUtil.formatInt(skippedCount)} شماره تکراری به‌صورت خودکار رد می‌شود.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            Text(
                                text = "بعد از ساخت گروهی می‌توانید نام مالک و مستاجر هر واحد را به‌سادگی ویرایش کنید.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("انصراف")
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Button(
                        onClick = { onConfirm(previewSpecs) },
                        enabled = previewSpecs.isNotEmpty() && previewSpecs.size <= 200,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("btn_confirm_bulk_add_units")
                    ) {
                        Text("ساخت ${PersianDateUtil.formatInt(previewSpecs.size)} واحد")
                    }
                }
            }
        }
    }
}
