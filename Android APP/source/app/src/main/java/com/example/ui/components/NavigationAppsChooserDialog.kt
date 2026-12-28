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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.OnStatusInfoContainer
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoContainer
import com.example.util.DeviceGeoPoint
import com.example.util.DeviceLocationTracker
import com.example.util.MapNavigationHelper
import com.example.util.PersianDateUtil
import java.util.Locale

@Composable
fun BuildingNavigationGuidanceCard(
    buildingName: String,
    buildingLat: Double,
    buildingLng: Double,
    deviceLocation: DeviceGeoPoint?,
    onOpenNavigationChooser: () -> Unit,
    modifier: Modifier = Modifier
) {
    val distanceMeters = deviceLocation?.let {
        DeviceLocationTracker.haversineDistanceMeters(it.latitude, it.longitude, buildingLat, buildingLng)
    }
    val bearingDegrees = deviceLocation?.let {
        MapNavigationHelper.computeBearingDegrees(it.latitude, it.longitude, buildingLat, buildingLng)
    }
    val summary = MapNavigationHelper.buildGuidanceSummary(deviceLocation, buildingLat, buildingLng)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = StatusInfoContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, StatusInfo.copy(alpha = 0.4f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("building_navigation_guidance_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StatusInfo.copy(alpha = 0.16f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Navigation,
                        contentDescription = "جهت‌نما به سمت ساختمان",
                        tint = StatusInfo,
                        modifier = Modifier
                            .padding(8.dp)
                            .rotate((bearingDegrees ?: 0.0).toFloat())
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (distanceMeters != null && distanceMeters <= 35.0) {
                            "رسیده‌اید به $buildingName"
                        } else {
                            "راهنمایی مسیر تا $buildingName"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = OnStatusInfoContainer
                    )
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.labelSmall,
                        color = OnStatusInfoContainer.copy(alpha = 0.9f)
                    )
                }
            }
            Button(
                onClick = onOpenNavigationChooser,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_open_navigation_chooser")
            ) {
                Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("شروع مسیریابی تا ساختمان (نشان، بلد، گوگل مپس)")
            }
        }
    }
}

@Composable
fun NavigationAppsChooserDialog(
    destinationTitle: String,
    destinationAddress: String,
    destinationLat: Double,
    destinationLng: Double,
    deviceLocation: DeviceGeoPoint?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val summary = MapNavigationHelper.buildGuidanceSummary(deviceLocation, destinationLat, destinationLng)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Directions, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("مسیریابی تا $destinationTitle", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                if (destinationAddress.isNotBlank()) {
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(destinationAddress, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = StatusInfoContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(summary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = OnStatusInfoContainer)
                        Text(
                            text = PersianDateUtil.toPersianDigits(
                                String.format(Locale.US, "مختصات: %.5f , %.5f", destinationLat, destinationLng)
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = OnStatusInfoContainer.copy(alpha = 0.8f)
                        )
                    }
                }

                Button(
                    onClick = {
                        MapNavigationHelper.openNeshanNavigation(context, destinationLat, destinationLng)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("nav_app_neshan")
                ) {
                    Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("مسیریابی با نشان (Neshan)", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = {
                        MapNavigationHelper.openBaladNavigation(context, destinationLat, destinationLng)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("nav_app_balad")
                ) {
                    Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("مسیریابی با بلد (Balad)", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = {
                        MapNavigationHelper.openGoogleMapsNavigation(context, destinationLat, destinationLng, destinationTitle)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("nav_app_google_maps")
                ) {
                    Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("مسیریابی با گوگل مپس (Google Maps)", fontWeight = FontWeight.Bold)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            MapNavigationHelper.openWazeNavigation(context, destinationLat, destinationLng)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("nav_app_waze")
                    ) {
                        Text("ویز (Waze)")
                    }
                    OutlinedButton(
                        onClick = {
                            MapNavigationHelper.openSystemMapChooser(context, destinationLat, destinationLng, destinationTitle)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("nav_app_system")
                    ) {
                        Text("سایر")
                    }
                }

                TextButton(
                    onClick = {
                        MapNavigationHelper.shareLocation(context, destinationTitle, destinationAddress, destinationLat, destinationLng)
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("nav_share_location")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("اشتراک‌گذاری لوکیشن ساختمان")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("بستن")
            }
        }
    )
}
