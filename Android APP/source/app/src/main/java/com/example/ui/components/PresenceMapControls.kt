package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.TechnicianEntity
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.PresenceFilter
import com.example.ui.viewmodel.PresenceMapMode
import com.example.ui.viewmodel.PresenceMapSnapshot
import com.example.ui.viewmodel.PresencePin
import com.example.ui.viewmodel.PresencePinCategory
import com.example.ui.viewmodel.UserRole

import androidx.compose.material3.Switch
import androidx.compose.foundation.layout.Column

@Composable
internal fun PresenceKpiRow(snapshot: PresenceMapSnapshot) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MapMetricChip(
                label = "افراد/مراجع داخل",
                value = "${snapshot.insideVisitorsCount} نفر",
                color = StatusWarning,
                modifier = Modifier.weight(1f)
            )
            MapMetricChip(
                label = "تعمیرکار آنلاین",
                value = "${snapshot.onlineTechsCount} متخصص",
                color = StatusSuccess,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MapMetricChip(
                label = "خانه‌های فعال",
                value = "${snapshot.activeServiceHomesCount} واحد",
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f)
            )
            MapMetricChip(
                label = "آگهی تخفیف‌دار",
                value = "${snapshot.activeOffersCount} پیشنهاد",
                color = StatusInfo,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
internal fun PresenceModeSwitcher(
    mapMode: PresenceMapMode,
    onChangeMode: (PresenceMapMode) -> Unit
) {
    val modeTabs = remember {
        listOf(
            LiquidGlassTabItem("نقشه موقعیت (GPS)", "map_mode_gps_button", icon = Icons.Default.Map),
            LiquidGlassTabItem("پلان طبقات", "map_mode_floorplan_button", icon = Icons.Default.Apartment)
        )
    }
    LiquidGlassSegmentedBar(
        items = modeTabs,
        selectedIndex = if (mapMode == PresenceMapMode.GPS_RADAR) 0 else 1,
        onSelect = { idx ->
            onChangeMode(if (idx == 0) PresenceMapMode.GPS_RADAR else PresenceMapMode.BUILDING_PLAN)
        },
        labelFontSize = 11.5.sp
    )
}

@Composable
internal fun PresenceFilterRow(
    snapshot: PresenceMapSnapshot,
    activeFilter: PresenceFilter,
    onSelectFilter: (PresenceFilter) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LiquidGlassFilterChip(
            selected = activeFilter == PresenceFilter.ALL,
            onClick = { onSelectFilter(PresenceFilter.ALL) },
            modifier = Modifier.testTag("map_filter_all")
        ) { Text("همه (${snapshot.pins.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
        LiquidGlassFilterChip(
            selected = activeFilter == PresenceFilter.PEOPLE_INSIDE,
            onClick = { onSelectFilter(PresenceFilter.PEOPLE_INSIDE) },
            modifier = Modifier.testTag("map_filter_people")
        ) { Text("افراد داخل (${snapshot.insideVisitorsCount})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
        LiquidGlassFilterChip(
            selected = activeFilter == PresenceFilter.TECHNICIANS,
            onClick = { onSelectFilter(PresenceFilter.TECHNICIANS) },
            modifier = Modifier.testTag("map_filter_techs")
        ) { Text("تعمیرکاران (${snapshot.onlineTechsCount})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
        LiquidGlassFilterChip(
            selected = activeFilter == PresenceFilter.ACTIVE_DISPATCH,
            onClick = { onSelectFilter(PresenceFilter.ACTIVE_DISPATCH) },
            modifier = Modifier.testTag("map_filter_dispatch")
        ) { Text("اعزام‌های فعال (${snapshot.dispatchedTechsCount})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
        LiquidGlassFilterChip(
            selected = activeFilter == PresenceFilter.ACTIVE_HOMES,
            onClick = { onSelectFilter(PresenceFilter.ACTIVE_HOMES) },
            modifier = Modifier.testTag("map_filter_active_homes")
        ) { Text("خانه‌های فعال (${snapshot.activeServiceHomesCount})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
        LiquidGlassFilterChip(
            selected = activeFilter == PresenceFilter.DISCOUNT_OFFERS,
            onClick = { onSelectFilter(PresenceFilter.DISCOUNT_OFFERS) },
            modifier = Modifier.testTag("map_filter_discount_offers")
        ) { Text("تخفیف‌دارها (${snapshot.activeOffersCount})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
    }
}

@Composable
internal fun PresenceGpsControlBar(
    hasLocationPermission: Boolean,
    isLocationEnabled: Boolean,
    deviceLocation: com.example.util.DeviceGeoPoint?,
    currentRole: UserRole,
    currentTechnician: TechnicianEntity?,
    onRequestPermission: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onRefreshGpsLocation: (Boolean) -> Unit,
    onUpdateTechnicianZone: (String, String) -> Unit,
    isLiveGpsSharingEnabled: Boolean = true,
    onToggleLiveGpsSharing: (Boolean) -> Unit = {}
) {
    if (!hasLocationPermission) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.MyLocation, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = "برای نمایش موقعیت زنده شما روی نقشه و محاسبه فاصله دقیق تا مجتمع، دسترسی مکان را فعال کنید.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = onRequestPermission,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("map_enable_gps_button")
                ) {
                    Text("فعال‌سازی GPS")
                }
            }
        }
    } else if (!isLocationEnabled) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth().testTag("map_location_disabled_banner")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.MyLocation, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Text(
                    text = "سرویس مکان‌یاب (Location) گوشی خاموش است و سیگنال GPS دریافت نمی‌شود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = onOpenLocationSettings,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("map_open_location_settings")
                ) {
                    Text("روشن کردن مکان")
                }
            }
        }
    } else {
        androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth().testTag("map_live_gps_readout")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiquidGlassStatusPulseDot(
                        color = if (deviceLocation != null) StatusSuccess else StatusWarning,
                        isLive = deviceLocation != null,
                        size = 6.dp
                    )
                    Icon(
                        Icons.Default.MyLocation,
                        contentDescription = null,
                        tint = if (deviceLocation != null) StatusSuccess else StatusWarning,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (deviceLocation != null) {
                            val provider = com.example.util.DeviceLocationTracker.providerLabelPersian(deviceLocation.provider)
                            val time = com.example.util.DeviceLocationTracker.formatFixTimePersian(deviceLocation.timestamp)
                            String.format(
                                java.util.Locale.US,
                                "GPS واقعی: %.5f, %.5f • %s • دقت ±%dم (%s)",
                                deviceLocation.latitude,
                                deviceLocation.longitude,
                                provider,
                                deviceLocation.accuracyMeters.toInt(),
                                time
                            )
                        } else {
                            "در حال قفل سیگنال GPS واقعی دستگاه..."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (currentRole == UserRole.TECHNICIAN && currentTechnician != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "اشتراک‌گذاری زنده GPS روی نقشه",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isLiveGpsSharingEnabled && currentTechnician.isOnline) {
                                    "مختصات شما به‌صورت زنده برای مدیر و ساکنین نمایش داده می‌شود"
                                } else {
                                    "ارسال خودکار موقعیت زنده متوقف است"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isLiveGpsSharingEnabled,
                            onCheckedChange = onToggleLiveGpsSharing,
                            modifier = Modifier.testTag("tech_live_gps_sharing_switch")
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { onRefreshGpsLocation(true) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("tech_checkin_gps_button")
                    ) {
                        Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ثبت GPS فعلی من")
                    }
                    listOf("لابی و نگهبانی", "پارکینگ ساختمان", "موتورخانه و آسانسور").forEach { zone ->
                        OutlinedButton(
                            onClick = { onUpdateTechnicianZone(currentTechnician.id, zone) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(zone)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PresencePinDirectoryStrip(
    visiblePins: List<PresencePin>,
    currentSelectedPinId: String?,
    onSelectPin: (PresencePin) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        visiblePins.filter { it.category != PresencePinCategory.BUILDING_ANCHOR }.forEach { pin ->
            val accent = pinAccentColor(pin.category)
            val isSel = pin.id == currentSelectedPinId
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isSel) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                border = BorderStroke(if (isSel) 1.5.dp else 1.dp, if (isSel) accent else MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clickable { onSelectPin(pin) }
                    .testTag("map_strip_item_${pin.id}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(accent))
                    Text(pin.title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Text("(${pin.badgeText})", style = MaterialTheme.typography.labelSmall, color = accent)
                }
            }
        }
    }
}
