package com.example.ui.components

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import com.example.util.DeviceGeoPoint
import com.example.util.DeviceLocationTracker
import java.util.Locale
import kotlin.math.abs

fun isDefaultFallbackLocation(lat: Double, lng: Double): Boolean =
    abs(lat - 35.7575) < 0.0005 && abs(lng - 51.4380) < 0.0005

@Composable
fun ManualGpsCoordinateEditor(
    latitude: Double,
    longitude: Double,
    isFetchingGps: Boolean,
    lastCapturedPoint: DeviceGeoPoint? = null,
    isLocationServicesDisabled: Boolean = false,
    onCoordinatesChange: (Double, Double) -> Unit,
    onCaptureGps: () -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showManualFields by remember { mutableStateOf(false) }
    var showMapPicker by remember { mutableStateOf(false) }
    var latInput by remember { mutableStateOf(String.format(Locale.US, "%.5f", latitude)) }
    var lngInput by remember { mutableStateOf(String.format(Locale.US, "%.5f", longitude)) }
    var coordError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(latitude, longitude) {
        if (!showManualFields) {
            latInput = String.format(Locale.US, "%.5f", latitude)
            lngInput = String.format(Locale.US, "%.5f", longitude)
        }
    }

    val isDefault = isDefaultFallbackLocation(latitude, longitude)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (isLocationServicesDisabled) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${testTagPrefix}_location_disabled_notice")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "سرویس موقعیت‌یاب (Location) گوشی خاموش است.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { DeviceLocationTracker.openLocationSettings(context) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("تنظیمات مکان")
                    }
                }
            }
        } else if (isDefault) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = StatusWarningContainer.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${testTagPrefix}_default_gps_notice")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = OnStatusWarningContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "مختصات پیش‌فرض ثبت شده است. شهر را انتخاب کنید یا GPS واقعی گوشی را دریافت نمایید.",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnStatusWarningContainer
                    )
                }
            }
        }

        if (lastCapturedPoint != null) {
            val providerName = DeviceLocationTracker.providerLabelPersian(lastCapturedPoint.provider)
            val time = DeviceLocationTracker.formatFixTimePersian(lastCapturedPoint.timestamp)
            Text(
                text = String.format(
                    Locale.US,
                    "دریافت واقعی: %s • دقت ±%d متر • %s",
                    providerName,
                    lastCapturedPoint.accuracyMeters.toInt(),
                    time
                ),
                style = MaterialTheme.typography.labelSmall,
                color = StatusSuccess,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.testTag("${testTagPrefix}_gps_fix_meta")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = String.format(Locale.US, "مختصات: %.5f, %.5f", latitude, longitude),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("${testTagPrefix}_coords_text")
            )
            TextButton(
                onClick = {
                    showManualFields = !showManualFields
                    coordError = null
                    if (showManualFields) {
                        latInput = String.format(Locale.US, "%.5f", latitude)
                        lngInput = String.format(Locale.US, "%.5f", longitude)
                    }
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("${testTagPrefix}_toggle_manual_gps")
            ) {
                Icon(Icons.Default.EditLocationAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (showManualFields) "بستن ویرایش دستی" else "ورود دستی مختصات")
            }
        }

        if (showManualFields) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = latInput,
                    onValueChange = { raw ->
                        latInput = raw.filter { it.isDigit() || it == '.' || it == '-' }
                        val parsedLat = latInput.toDoubleOrNull()
                        val parsedLng = lngInput.toDoubleOrNull()
                        if (parsedLat != null && parsedLat in -90.0..90.0 && parsedLng != null && parsedLng in -180.0..180.0) {
                            coordError = null
                            onCoordinatesChange(parsedLat, parsedLng)
                        } else {
                            coordError = "محدوده مجاز عرض (-90 تا 90) و طول (-180 تا 180) را وارد کنید."
                        }
                    },
                    label = { Text("عرض جغرافیایی (Lat)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("${testTagPrefix}_manual_lat")
                )
                OutlinedTextField(
                    value = lngInput,
                    onValueChange = { raw ->
                        lngInput = raw.filter { it.isDigit() || it == '.' || it == '-' }
                        val parsedLat = latInput.toDoubleOrNull()
                        val parsedLng = lngInput.toDoubleOrNull()
                        if (parsedLat != null && parsedLat in -90.0..90.0 && parsedLng != null && parsedLng in -180.0..180.0) {
                            coordError = null
                            onCoordinatesChange(parsedLat, parsedLng)
                        } else {
                            coordError = "محدوده مجاز عرض (-90 تا 90) و طول (-180 تا 180) را وارد کنید."
                        }
                    },
                    label = { Text("طول جغرافیایی (Lng)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("${testTagPrefix}_manual_lng")
                )
            }
            if (coordError != null) {
                Text(
                    text = coordError.orEmpty(),
                    color = StatusError,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { showMapPicker = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("${testTagPrefix}_pick_on_map_button")
            ) {
                Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("انتخاب روی نقشه")
            }
            OutlinedButton(
                onClick = onCaptureGps,
                enabled = !isFetchingGps,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("${testTagPrefix}_capture_gps_button")
            ) {
                Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isFetchingGps) "در حال دریافت..." else "دریافت GPS گوشی")
            }
        }
    }

    if (showMapPicker) {
        BuildingLocationPickerDialog(
            initialLatitude = latitude,
            initialLongitude = longitude,
            onConfirm = { pickedLat, pickedLng ->
                latInput = String.format(Locale.US, "%.5f", pickedLat)
                lngInput = String.format(Locale.US, "%.5f", pickedLng)
                coordError = null
                onCoordinatesChange(pickedLat, pickedLng)
                showMapPicker = false
            },
            onDismiss = { showMapPicker = false }
        )
    }
}
