package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalGlassColors
import com.example.ui.theme.StatusSuccess
import com.example.ui.viewmodel.PresenceFilter
import com.example.ui.viewmodel.PresenceMapSnapshot
import com.example.ui.viewmodel.PresencePin
import com.example.util.DeviceLocationTracker
import com.example.util.MapRouteResult
import com.example.util.PersianDateUtil
import java.util.Locale

@Composable
internal fun FloatingMapTopBar(
    buildingName: String,
    isDarkMap: Boolean,
    onBack: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenFloorPlan: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    val pillBg = if (isDarkMap) Color(0xE8131C2B) else glassColors.floatingFillTop.copy(alpha = 0.94f)
    val pillBorderBrush = if (isDarkMap) {
        Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.34f), Color.White.copy(alpha = 0.08f), Color(0xFF7CB4FF).copy(alpha = 0.24f))
        )
    } else {
        glassSpecularBorderBrush()
    }
    val textFg = if (isDarkMap) Color(0xFFF1F5F9) else MaterialTheme.colorScheme.onSurface
    val subFg = if (isDarkMap) Color(0xFF94A3B8) else MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MapControlIconButton(
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "بازگشت",
            onClick = onBack,
            tag = "presence_map_back_button",
            isDarkMap = isDarkMap
        )

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = pillBg,
            border = BorderStroke(1.dp, pillBorderBrush),
            shadowElevation = 6.dp,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(24.dp))
                .clickable(onClick = onOpenSearch)
                .testTag("map_floating_search_bar")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "جستجو",
                    tint = if (isDarkMap) Color(0xFF7CB4FF) else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "جستجوی آدرس، محله یا پین...",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = textFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (buildingName.isNotBlank()) {
                        Text(
                            text = buildingName,
                            fontSize = 10.sp,
                            color = subFg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        MapControlIconButton(
            icon = Icons.Default.Apartment,
            contentDescription = "نقشه طبقات ساختمان",
            onClick = onOpenFloorPlan,
            tag = "map_mode_floorplan_button",
            isDarkMap = isDarkMap
        )
    }
}

@Composable
internal fun FloatingMapFilterStrip(
    snapshot: PresenceMapSnapshot,
    activeFilter: PresenceFilter,
    isDarkMap: Boolean,
    onSelectFilter: (PresenceFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    val items = listOf(
        Triple(PresenceFilter.ALL, "همه (${PersianDateUtil.formatInt(snapshot.pins.size)})", "map_filter_all"),
        Triple(PresenceFilter.PEOPLE_INSIDE, "حاضرین (${PersianDateUtil.formatInt(snapshot.insideVisitorsCount)})", "map_filter_people"),
        Triple(PresenceFilter.TECHNICIANS, "تعمیرکاران (${PersianDateUtil.formatInt(snapshot.onlineTechsCount)})", "map_filter_techs"),
        Triple(PresenceFilter.ACTIVE_DISPATCH, "اعزام (${PersianDateUtil.formatInt(snapshot.dispatchedTechsCount)})", "map_filter_dispatch"),
        Triple(PresenceFilter.ACTIVE_HOMES, "درخواست فعال (${PersianDateUtil.formatInt(snapshot.activeServiceHomesCount)})", "map_filter_active_homes"),
        Triple(PresenceFilter.DISCOUNT_OFFERS, "تخفیف (${PersianDateUtil.formatInt(snapshot.activeOffersCount)})", "map_filter_discount_offers")
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { (filter, label, tag) ->
            val selected = activeFilter == filter
            val bg = when {
                selected -> MaterialTheme.colorScheme.primary
                isDarkMap -> Color(0xE61A222D)
                else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
            }
            val fg = when {
                selected -> MaterialTheme.colorScheme.onPrimary
                isDarkMap -> Color(0xFFE2E8F0)
                else -> MaterialTheme.colorScheme.onSurface
            }
            val border = when {
                selected -> MaterialTheme.colorScheme.primary
                isDarkMap -> Color.White.copy(alpha = 0.14f)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = bg,
                border = BorderStroke(1.dp, border),
                shadowElevation = if (selected) 5.dp else 2.dp,
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onSelectFilter(filter) }
                    .testTag(tag)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        color = fg,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
internal fun FloatingMapSideControls(
    isDarkMap: Boolean,
    compassBearingDeg: Float,
    canPickBuildingLocation: Boolean,
    hasOffers: Boolean,
    isGpsReady: Boolean,
    onOpenLayers: () -> Unit,
    onOpenLegend: () -> Unit,
    onCompassClick: () -> Unit,
    onOpenGpsSheet: () -> Unit,
    onOpenDirectory: () -> Unit,
    onOpenOffers: () -> Unit,
    onStartBuildingPicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        MapControlIconButton(
            icon = Icons.Default.Layers,
            contentDescription = "تغییر لایه نقشه",
            onClick = onOpenLayers,
            tag = "map_layers_button",
            isDarkMap = isDarkMap
        )
        MapControlIconButton(
            icon = Icons.Default.Info,
            contentDescription = "راهنمای رنگ‌ها و نمادها",
            onClick = onOpenLegend,
            tag = "map_legend_button",
            isDarkMap = isDarkMap
        )
        // Compass needle pointing toward building / north reset
        Surface(
            shape = CircleShape,
            color = if (isDarkMap) Color(0xEB1A222D) else MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            border = BorderStroke(
                1.dp,
                if (isDarkMap) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
            ),
            shadowElevation = 5.dp
        ) {
            IconButton(
                onClick = onCompassClick,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("map_compass_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Explore,
                    contentDescription = "قطب‌نما و تنظیم مرکز",
                    tint = if (isDarkMap) Color(0xFF7CB4FF) else MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(compassBearingDeg)
                )
            }
        }
        MapControlIconButton(
            icon = Icons.Default.GpsFixed,
            contentDescription = "وضعیت GPS و حریم خصوصی",
            onClick = onOpenGpsSheet,
            tag = "presence_map_refresh_gps",
            isActive = isGpsReady,
            isDarkMap = isDarkMap
        )
        MapControlIconButton(
            icon = Icons.Default.People,
            contentDescription = "فهرست نفرات و آمار زنده",
            onClick = onOpenDirectory,
            tag = "map_directory_popup_button",
            isDarkMap = isDarkMap
        )
        if (hasOffers) {
            MapControlIconButton(
                icon = Icons.Default.LocalOffer,
                contentDescription = "پیشنهادهای تخفیف‌دار",
                onClick = onOpenOffers,
                tag = "map_offers_popup_button",
                isDarkMap = isDarkMap
            )
        }
        if (canPickBuildingLocation) {
            MapControlIconButton(
                icon = Icons.Default.EditLocationAlt,
                contentDescription = "انتخاب موقعیت ساختمان روی نقشه",
                onClick = onStartBuildingPicker,
                tag = "presence_map_pick_building_location",
                isDarkMap = isDarkMap
            )
        }
    }
}

@Composable
internal fun FloatingMapZoomControls(
    followMode: MapFollowMode,
    isDarkMap: Boolean,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onCycleFollowMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        MapControlIconButton(
            icon = Icons.Default.Add,
            contentDescription = "بزرگ‌نمایی نقشه",
            onClick = onZoomIn,
            tag = "map_zoom_in",
            isDarkMap = isDarkMap
        )
        MapControlIconButton(
            icon = Icons.Default.Remove,
            contentDescription = "کوچک‌نمایی نقشه",
            onClick = onZoomOut,
            tag = "map_zoom_out",
            isDarkMap = isDarkMap
        )
        MapControlIconButton(
            icon = when (followMode) {
                MapFollowMode.MY_GPS -> Icons.Default.MyLocation
                MapFollowMode.BUILDING -> Icons.Default.Lock
                MapFollowMode.NONE -> Icons.Default.MyLocation
            },
            contentDescription = "قفل دوربین: ${followMode.persianLabel}",
            onClick = onCycleFollowMode,
            tag = "map_recenter",
            isActive = followMode != MapFollowMode.NONE,
            isDarkMap = isDarkMap
        )
    }
}

@Composable
internal fun FloatingSelectedPinCard(
    pin: PresencePin,
    activeRoute: MapRouteResult?,
    isDarkMap: Boolean,
    onOpenDetails: () -> Unit,
    onOpenNavigation: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = pinAccentColor(pin.category)
    val glassColors = LocalGlassColors.current
    val cardBg = if (isDarkMap) Color(0xEE111A2B) else glassColors.denseFillTop.copy(alpha = 0.96f)
    val textFg = if (isDarkMap) Color(0xFFF8FAFC) else MaterialTheme.colorScheme.onSurface
    val subFg = if (isDarkMap) Color(0xFF94A3B8) else MaterialTheme.colorScheme.onSurfaceVariant
    val borderBrush = if (isDarkMap) {
        Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.08f), accent.copy(alpha = 0.38f))
        )
    } else {
        glassSpecularBorderBrush(accentTint = accent)
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = cardBg,
        border = BorderStroke(1.2.dp, borderBrush),
        shadowElevation = 10.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("map_floating_selected_pin_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                    Text(
                        text = pin.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = textFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = pin.subtitle.ifBlank { pinCategoryLabel(pin.category) },
                        style = MaterialTheme.typography.labelSmall,
                        color = subFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accent.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = pin.badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (activeRoute != null && activeRoute.distanceMeters > 35.0) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = StatusSuccess.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DirectionsCar,
                            contentDescription = null,
                            tint = StatusSuccess,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = buildString {
                                append(if (activeRoute.isRoadRoute) "مسیر واقعی: " else "مسیر تقریبی: ")
                                append(DeviceLocationTracker.formatDistancePersian(activeRoute.distanceMeters))
                                append(" • زمان رسیدن ~")
                                append(PersianDateUtil.formatInt(activeRoute.etaMinutes))
                                append(" دقیقه")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = StatusSuccess
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onOpenDetails,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("map_open_pin_details_button")
                ) {
                    Text("جزئیات و عملیات", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                }
                Button(
                    onClick = onOpenNavigation,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("map_open_navigation_button")
                ) {
                    Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("مسیریابی", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
internal fun FloatingPickerConfirmBar(
    lat: Double,
    lng: Double,
    isDarkMap: Boolean,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    val cardBg = if (isDarkMap) Color(0xF2111A2B) else glassColors.denseFillTop.copy(alpha = 0.97f)
    val textFg = if (isDarkMap) Color(0xFFF8FAFC) else MaterialTheme.colorScheme.onSurface
    val borderBrush = glassSpecularBorderBrush(accentTint = MaterialTheme.colorScheme.primary)

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = cardBg,
        border = BorderStroke(1.5.dp, borderBrush),
        shadowElevation = 10.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("map_picker_confirm_bar")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "نقشه را جابه‌جا کنید تا نشانگر دقیقاً روی ساختمان قرار گیرد",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = textFg
            )
            Text(
                text = "مختصات انتخابی: ${PersianDateUtil.toPersianDigits(String.format(Locale.US, "%.5f، %.5f", lat, lng))}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("map_picker_cancel_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("انصراف", fontSize = 12.sp)
                }
                Button(
                    onClick = onConfirm,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.4f)
                        .heightIn(min = 48.dp)
                        .testTag("map_picker_confirm_button")
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("ثبت موقعیت ساختمان", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
