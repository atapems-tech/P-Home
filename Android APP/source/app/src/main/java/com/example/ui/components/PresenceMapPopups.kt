package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ServiceOfferEntity
import com.example.data.model.TechnicianEntity
import com.example.data.repository.UnitDebtSplit
import com.example.ui.viewmodel.PresenceMapSnapshot
import com.example.ui.viewmodel.PresencePin
import com.example.ui.viewmodel.PresencePinCategory
import com.example.ui.viewmodel.UserRole
import com.example.util.DeviceGeoPoint
import com.example.util.MapSearchPlace
import com.example.util.MapTileLayer
import com.example.util.OnlineMapIntelligence
import com.example.util.PersianDateUtil
import kotlinx.coroutines.delay

@Composable
internal fun MapPopupDialogShell(
    title: String,
    subtitle: String? = null,
    onDismiss: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LiquidGlassDialogContainer(
            shape = RoundedCornerShape(28.dp),
            tier = GlassTier.DENSE,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 22.dp)
                .heightIn(max = 720.dp)
                .testTag(testTag)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "بستن")
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
internal fun MapLayersPopupDialog(
    selectedLayer: MapTileLayer,
    onSelectLayer: (MapTileLayer) -> Unit,
    onDismiss: () -> Unit
) {
    MapPopupDialogShell(
        title = "انتخاب لایه نقشه",
        subtitle = "سبک نمایش کاشی‌های آنلاین",
        onDismiss = onDismiss,
        testTag = "map_layers_popup_dialog"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MapTileLayer.entries.forEach { layer ->
                val isSelected = selectedLayer == layer
                val icon = when (layer) {
                    MapTileLayer.SIMPLE -> Icons.Default.LightMode
                    MapTileLayer.STANDARD -> Icons.Default.Map
                    MapTileLayer.DARK -> Icons.Default.DarkMode
                }
                val swatchColor = when (layer) {
                    MapTileLayer.SIMPLE -> Color(0xFFF1F5F9)
                    MapTileLayer.STANDARD -> Color(0xFFE2E8D8)
                    MapTileLayer.DARK -> Color(0xFF1E293B)
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                    border = BorderStroke(
                        if (isSelected) 2.dp else 1.dp,
                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            onSelectLayer(layer)
                            onDismiss()
                        }
                        .testTag("map_layer_option_${layer.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(swatchColor)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = layer.persianLabel,
                                tint = if (layer.isDark) Color(0xFF93C5FD) else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = layer.persianLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = layer.description,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "انتخاب شده",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun MapLegendPopupDialog(
    onDismiss: () -> Unit
) {
    MapPopupDialogShell(
        title = "راهنمای رنگ‌ها و نمادهای نقشه",
        subtitle = "شناخت سریع پین‌ها، مسیر و کلاسترها",
        onDismiss = onDismiss,
        testTag = "map_legend_popup_dialog"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            PresencePinCategory.entries.forEach { cat ->
                val color = pinAccentColor(cat)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(color)
                    )
                    Text(
                        text = pinCategoryLabel(cat),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 4.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("۳", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Text(
                    text = "دایره شمارشگر (کلاستر): لمس برای بزرگ‌نمایی روی پین‌های نزدیک",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .width(24.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.primary)
                )
                Text(
                    text = "خط آبی ممتد: مسیر واقعی جاده‌ای • خط‌چین: مسیر تقریبی آفلاین",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun MapSearchPopupDialog(
    pins: List<PresencePin>,
    canSetBuildingLocation: Boolean,
    onSelectPin: (PresencePin) -> Unit,
    onSelectPlace: (MapSearchPlace) -> Unit,
    onSetBuildingLocationFromPlace: (MapSearchPlace) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var placeResults by remember { mutableStateOf<List<MapSearchPlace>>(emptyList()) }

    val matchedPins = remember(query, pins) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) pins.take(5)
        else pins.filter {
            it.title.lowercase().contains(q) ||
                it.subtitle.lowercase().contains(q) ||
                it.zoneLabel.lowercase().contains(q)
        }
    }

    LaunchedEffect(query) {
        val q = query.trim()
        if (q.length < 2) {
            placeResults = emptyList()
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        delay(320)
        placeResults = OnlineMapIntelligence.searchPlaces(q)
        isSearching = false
    }

    MapPopupDialogShell(
        title = "جستجوی آدرس، محله یا پین",
        subtitle = "پشتیبانی آنلاین (Nominatim) و شهرهای ایران (آفلاین)",
        onDismiss = onDismiss,
        testTag = "map_search_popup_dialog"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("مثلاً: ونک، سعادت‌آباد، اصفهان، یا نام تکنسین") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (isSearching) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "پاک کردن")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("map_search_popup_input")
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (placeResults.isNotEmpty()) {
                    item {
                        Text(
                            text = "مکان‌ها و محله‌های یافت‌شده",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    items(placeResults, key = { it.id }) { place ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectPlace(place)
                                    onDismiss()
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = place.title,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (place.subtitle.isNotBlank()) {
                                        Text(
                                            text = place.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (canSetBuildingLocation) {
                                    TextButton(
                                        onClick = {
                                            onSetBuildingLocationFromPlace(place)
                                            onDismiss()
                                        }
                                    ) {
                                        Icon(Icons.Default.EditLocationAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text("ثبت", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                if (matchedPins.isNotEmpty()) {
                    item {
                        Text(
                            text = "پین‌های فعال روی نقشه",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    items(matchedPins, key = { it.id }) { pin ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectPin(pin)
                                    onDismiss()
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(pinAccentColor(pin.category))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pin.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                    Text(pin.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Icon(Icons.Default.MyLocation, contentDescription = "فوکوس", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun MapGpsPrivacyPopupDialog(
    hasLocationPermission: Boolean,
    isLocationEnabled: Boolean,
    deviceLocation: DeviceGeoPoint?,
    currentRole: UserRole,
    currentTechnician: TechnicianEntity?,
    snapshot: PresenceMapSnapshot,
    isLiveGpsSharingEnabled: Boolean,
    isMissionOnlyGpsEnabled: Boolean,
    onRequestPermission: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onRefreshGpsLocation: (Boolean) -> Unit,
    onUpdateTechnicianZone: (String, String) -> Unit,
    onToggleLiveGpsSharing: (Boolean) -> Unit,
    onToggleMissionOnlyGps: (Boolean) -> Unit,
    onOpenNavigationChooser: () -> Unit,
    onDismiss: () -> Unit
) {
    MapPopupDialogShell(
        title = "GPS، مسیریابی و حریم خصوصی",
        subtitle = if (currentRole == UserRole.TECHNICIAN) "کنترل اشتراک‌گذاری زنده مکان تکنسین" else "وضعیت سیگنال و هدایت به ساختمان",
        onDismiss = onDismiss,
        testTag = "map_gps_privacy_popup_dialog"
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                PresenceGpsControlBar(
                    hasLocationPermission = hasLocationPermission,
                    isLocationEnabled = isLocationEnabled,
                    deviceLocation = deviceLocation,
                    currentRole = currentRole,
                    currentTechnician = currentTechnician,
                    onRequestPermission = onRequestPermission,
                    onOpenLocationSettings = onOpenLocationSettings,
                    onRefreshGpsLocation = onRefreshGpsLocation,
                    onUpdateTechnicianZone = onUpdateTechnicianZone,
                    isLiveGpsSharingEnabled = isLiveGpsSharingEnabled,
                    onToggleLiveGpsSharing = onToggleLiveGpsSharing
                )
            }
            if (currentRole == UserRole.TECHNICIAN) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tech_mission_only_gps_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = "حریم خصوصی موقعیت تکنسین",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "اشتراک مکان فقط در زمان ماموریت",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "در صورت فعال‌سازی، موقعیت شما فقط هنگام داشتن سفارش «اعزام‌شده» یا «در حال انجام» ارسال می‌شود.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = isMissionOnlyGpsEnabled,
                                onCheckedChange = onToggleMissionOnlyGps,
                                modifier = Modifier.testTag("tech_mission_only_gps_switch")
                            )
                        }
                    }
                }
            }
            item {
                BuildingNavigationGuidanceCard(
                    buildingName = snapshot.buildingName,
                    buildingLat = snapshot.buildingLat,
                    buildingLng = snapshot.buildingLng,
                    deviceLocation = deviceLocation,
                    onOpenNavigationChooser = {
                        onDismiss()
                        onOpenNavigationChooser()
                    }
                )
            }
        }
    }
}

@Composable
internal fun MapDirectoryPopupDialog(
    snapshot: PresenceMapSnapshot,
    visiblePins: List<PresencePin>,
    currentSelectedPinId: String?,
    onSelectPin: (PresencePin) -> Unit,
    onDismiss: () -> Unit
) {
    MapPopupDialogShell(
        title = "آمار زنده و فهرست پین‌ها",
        subtitle = "${PersianDateUtil.formatInt(visiblePins.size)} مورد روی نقشه",
        onDismiss = onDismiss,
        testTag = "map_directory_popup_dialog"
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 500.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { PresenceKpiRow(snapshot) }
            items(visiblePins, key = { it.id }) { pin ->
                val isSelected = pin.id == currentSelectedPinId
                val accent = pinAccentColor(pin.category)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) accent else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            onSelectPin(pin)
                            onDismiss()
                        }
                        .testTag("map_strip_item_${pin.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pin.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = pin.subtitle.ifBlank { pin.zoneLabel },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = accent.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = pin.badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun MapPinDetailsPopupDialog(
    pin: PresencePin,
    deviceLocation: DeviceGeoPoint?,
    serviceOffers: List<ServiceOfferEntity>,
    canBookOffers: Boolean,
    formatCurrency: (Long) -> String,
    onRecordVisitorExit: (String) -> Unit,
    onOpenOrderById: ((String) -> Unit)?,
    onBookOfferClick: ((ServiceOfferEntity) -> Unit)?,
    onDismiss: () -> Unit
) {
    MapPopupDialogShell(
        title = pin.title,
        subtitle = pinCategoryLabel(pin.category),
        onDismiss = onDismiss,
        testTag = "map_pin_details_popup_dialog"
    ) {
        LazyColumn(modifier = Modifier.fillMaxWidth()) {
            item {
                PresencePinInspectorCard(
                    pin = pin,
                    deviceLocation = deviceLocation,
                    onRecordVisitorExit = {
                        onRecordVisitorExit(it)
                        onDismiss()
                    },
                    onOpenOrderById = if (onOpenOrderById != null) {
                        { id ->
                            onDismiss()
                            onOpenOrderById(id)
                        }
                    } else null,
                    serviceOffers = serviceOffers,
                    onBookOfferClick = if (canBookOffers && onBookOfferClick != null) {
                        { offer ->
                            onDismiss()
                            onBookOfferClick(offer)
                        }
                    } else null,
                    formatCurrency = formatCurrency
                )
            }
        }
    }
}

@Composable
internal fun MapOffersPopupDialog(
    offers: List<ServiceOfferEntity>,
    formatCurrency: (Long) -> String,
    canBookOffers: Boolean,
    onBookOfferClick: (ServiceOfferEntity) -> Unit,
    onDismiss: () -> Unit
) {
    MapPopupDialogShell(
        title = "پیشنهادها و خدمات تخفیف‌دار",
        subtitle = "${PersianDateUtil.formatInt(offers.size)} پیشنهاد فعال",
        onDismiss = onDismiss,
        testTag = "map_offers_popup_dialog"
    ) {
        LiveMapOffersStrip(
            offers = offers,
            formatCurrency = formatCurrency,
            canBookOffers = canBookOffers,
            onBookOfferClick = {
                onDismiss()
                onBookOfferClick(it)
            }
        )
    }
}

@Composable
internal fun MapFloorPlanPopupDialog(
    snapshot: PresenceMapSnapshot,
    selectedPinId: String?,
    debtSplits: Map<String, UnitDebtSplit>,
    onSelectPin: (PresencePin) -> Unit,
    onDismiss: () -> Unit
) {
    MapPopupDialogShell(
        title = "نقشه طبقات و مشاعات ساختمان",
        subtitle = snapshot.buildingName,
        onDismiss = onDismiss,
        testTag = "map_floor_plan_popup_dialog"
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(500.dp)
        ) {
            BuildingFloorPlanMap(
                snapshot = snapshot,
                selectedPinId = selectedPinId,
                onSelectPin = {
                    onSelectPin(it)
                    onDismiss()
                },
                debtSplits = debtSplits,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
internal fun MapClusterPickerPopupDialog(
    pins: List<PresencePin>,
    onSelectPin: (PresencePin) -> Unit,
    onDismiss: () -> Unit
) {
    MapPopupDialogShell(
        title = "پین‌های این محدوده (${PersianDateUtil.formatInt(pins.size)})",
        subtitle = "یکی از موارد را انتخاب کنید",
        onDismiss = onDismiss,
        testTag = "map_cluster_picker_popup_dialog"
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 380.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(pins, key = { it.id }) { pin ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            onSelectPin(pin)
                            onDismiss()
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(pinAccentColor(pin.category))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pin.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            Text(pin.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
