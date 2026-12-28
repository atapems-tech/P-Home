package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.HomeRepairService
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.PresencePin
import com.example.ui.viewmodel.PresencePinCategory
import com.example.util.PersianDateUtil

@Composable
internal fun MapStatusOverlayBadge(
    isLoadingTiles: Boolean,
    loadedVisibleCount: Int,
    isOfflineTileState: Boolean,
    isDarkMap: Boolean = false,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!isLoadingTiles && loadedVisibleCount > 0 && !isOfflineTileState) return

    val containerColor = if (isDarkMap) Color(0xE618202B) else MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
    val textColor = if (isDarkMap) Color(0xFFE7ECF2) else MaterialTheme.colorScheme.onSurface
    val accentColor = if (isDarkMap) Color(0xFF7CB4FF) else MaterialTheme.colorScheme.primary

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        shadowElevation = 4.dp,
        modifier = modifier
            .then(
                if (isOfflineTileState && !isLoadingTiles) {
                    Modifier.clickable { onRetry() }
                } else Modifier
            )
            .testTag("map_status_overlay_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            when {
                isLoadingTiles -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(13.dp),
                        strokeWidth = 2.dp,
                        color = accentColor
                    )
                    Text(
                        text = "در حال بارگذاری نقشه...",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = textColor
                    )
                }
                else -> {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "تلاش مجدد دریافت نقشه",
                        modifier = Modifier.size(14.dp),
                        tint = accentColor
                    )
                    Text(
                        text = "حالت آفلاین • تلاش مجدد",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                }
            }
        }
    }
}

@Composable
internal fun MapControlIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tag: String,
    isActive: Boolean = false,
    isDarkMap: Boolean = false,
    modifier: Modifier = Modifier
) {
    val activeBg = MaterialTheme.colorScheme.primary
    val idleBg = if (isDarkMap) Color(0xEB1A222D) else MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
    val bgColor by animateColorAsState(if (isActive) activeBg else idleBg, label = "map_btn_bg")
    val tintColor = when {
        isActive -> MaterialTheme.colorScheme.onPrimary
        isDarkMap -> Color(0xFFE7EEF7)
        else -> MaterialTheme.colorScheme.onSurface
    }
    val borderColor = when {
        isActive -> activeBg
        isDarkMap -> Color.White.copy(alpha = 0.16f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
    }

    Surface(
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 5.dp,
        modifier = modifier
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(48.dp)
                .testTag(tag)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tintColor,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

@Composable
internal fun MapPinMarker(
    pin: PresencePin,
    isSelected: Boolean,
    onClick: () -> Unit,
    isDarkMap: Boolean = false,
    modifier: Modifier = Modifier
) {
    val accentColor = pinAccentColor(pin.category)
    val icon = when (pin.category) {
        PresencePinCategory.BUILDING_ANCHOR -> Icons.Default.Apartment
        PresencePinCategory.MY_GPS -> Icons.Default.MyLocation
        PresencePinCategory.VISITOR_INSIDE -> Icons.Default.Person
        PresencePinCategory.ACTIVE_SERVICE_HOME -> Icons.Default.HomeRepairService
        PresencePinCategory.TECH_DISPATCHED,
        PresencePinCategory.TECH_ONLINE,
        PresencePinCategory.TECH_OFFLINE -> Icons.Default.Engineering
    }
    val isLiveTech = (pin.category == PresencePinCategory.TECH_ONLINE || pin.category == PresencePinCategory.TECH_DISPATCHED) &&
        pin.locationUpdatedAt > 0L

    val cardBg = when {
        isSelected -> accentColor
        isDarkMap -> Color(0xF21A222D)
        else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
    }
    val contentFg = when {
        isSelected -> Color.White
        isDarkMap -> Color(0xFFF1F5F9)
        else -> MaterialTheme.colorScheme.onSurface
    }
    val elevation by animateDpAsState(
        targetValue = if (isSelected) 10.dp else 5.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "pin_elevation"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = cardBg,
            contentColor = contentFg,
            border = BorderStroke(
                width = if (isSelected) 2.2.dp else 1.5.dp,
                color = if (isSelected) Color.White else accentColor
            ),
            shadowElevation = elevation,
            modifier = Modifier.heightIn(min = 42.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) Color.White.copy(alpha = 0.24f) else accentColor.copy(alpha = 0.16f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = pin.title,
                        tint = if (isSelected) Color.White else accentColor,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isLiveTech) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) Color.White else StatusSuccess)
                            )
                        }
                        Text(
                            text = pin.title,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = contentFg
                        )
                    }
                    Text(
                        text = if (pin.bestDiscountPercent > 0) {
                            "${PersianDateUtil.formatInt(pin.bestDiscountPercent)}٪ تخفیف"
                        } else {
                            pin.badgeText
                        },
                        fontSize = 9.sp,
                        color = if (isSelected) Color.White.copy(alpha = 0.92f) else accentColor,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        // Pin stem + anchor dot
        Box(
            modifier = Modifier
                .width(2.5.dp)
                .height(6.dp)
                .background(if (isSelected) accentColor else accentColor.copy(alpha = 0.85f))
        )
        Box(
            modifier = Modifier
                .size(if (isSelected) 10.dp else 7.dp)
                .clip(CircleShape)
                .background(accentColor)
        )
    }
}

@Composable
internal fun MapClusterMarker(
    count: Int,
    accentColor: Color,
    isDarkMap: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ringColor = accentColor.copy(alpha = 0.28f)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(54.dp)
            .clip(CircleShape)
            .background(ringColor)
            .clickable(onClick = onClick)
    ) {
        Surface(
            shape = CircleShape,
            color = accentColor,
            border = BorderStroke(2.5.dp, if (isDarkMap) Color(0xFF0F141A) else Color.White),
            shadowElevation = 7.dp,
            modifier = Modifier.size(38.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = PersianDateUtil.formatInt(count),
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp
                )
            }
        }
    }
}

@Composable
fun pinAccentColor(category: PresencePinCategory): Color {
    return when (category) {
        PresencePinCategory.BUILDING_ANCHOR -> MaterialTheme.colorScheme.primary
        PresencePinCategory.MY_GPS -> StatusInfo
        PresencePinCategory.VISITOR_INSIDE -> StatusWarning
        PresencePinCategory.TECH_DISPATCHED -> MaterialTheme.colorScheme.tertiary
        PresencePinCategory.TECH_ONLINE -> StatusSuccess
        PresencePinCategory.TECH_OFFLINE -> StatusError
        PresencePinCategory.ACTIVE_SERVICE_HOME -> MaterialTheme.colorScheme.secondary
    }
}

fun pinCategoryLabel(category: PresencePinCategory): String = when (category) {
    PresencePinCategory.BUILDING_ANCHOR -> "ساختمان اصلی"
    PresencePinCategory.MY_GPS -> "موقعیت من"
    PresencePinCategory.VISITOR_INSIDE -> "مهمان / مراجعه‌کننده حاضر"
    PresencePinCategory.TECH_DISPATCHED -> "تکنسین در مسیر ماموریت"
    PresencePinCategory.TECH_ONLINE -> "تکنسین آنلاین"
    PresencePinCategory.TECH_OFFLINE -> "تکنسین آفلاین"
    PresencePinCategory.ACTIVE_SERVICE_HOME -> "واحد دارای درخواست فعال"
}
