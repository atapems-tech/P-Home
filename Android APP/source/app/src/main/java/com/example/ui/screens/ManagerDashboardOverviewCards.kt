package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BuildingEntity
import com.example.data.model.UnitEntity
import com.example.ui.components.GlassTier
import com.example.ui.components.LiquidGlassAnimatedText
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.formatAreaDisplay
import com.example.ui.components.glassInnerWell
import com.example.ui.components.liquidGlassSurface
import com.example.ui.components.pressScaleClickable
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.util.PersianDateUtil

@Composable
fun ManagerUnitsOverviewCard(
    units: List<UnitEntity>,
    formatCurrency: (Long) -> String,
    onAddUnitClick: () -> Unit,
    onViewAllUnits: () -> Unit,
    pendingUnitsCount: Int = units.count { it.membershipStatus.equals("Pending", ignoreCase = true) }
) {
    LiquidGlassCard(
        shape = RoundedCornerShape(24.dp),
        tier = GlassTier.CARD,
        accentTint = MaterialTheme.colorScheme.primary,
        elevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_firestore_units_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .glassInnerWell(
                                shape = RoundedCornerShape(12.dp),
                                accentTint = MaterialTheme.colorScheme.primary
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Apartment,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "واحدهای ساختمان",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${PersianDateUtil.formatInt(units.size)} واحد ثبت‌شده",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Button(
                    onClick = onAddUnitClick,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_add_unit_to_firestore"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("واحد جدید", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }

            if (pendingUnitsCount > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressScaleClickable(
                            pressedScale = 0.975f,
                            shape = RoundedCornerShape(12.dp)
                        ) { onViewAllUnits() }
                        .glassInnerWell(shape = RoundedCornerShape(12.dp), accentTint = StatusWarning)
                        .testTag("badge_pending_units")
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "${PersianDateUtil.formatInt(pendingUnitsCount)} درخواست عضویت در انتظار تأیید",
                        color = StatusWarning,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (units.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(units.take(6)) { unit ->
                        Column(
                            modifier = Modifier
                                .width(164.dp)
                                .pressScaleClickable(
                                    pressedScale = 0.955f,
                                    shape = RoundedCornerShape(16.dp)
                                ) { onViewAllUnits() }
                                .glassInnerWell(
                                    shape = RoundedCornerShape(16.dp),
                                    accentTint = if (unit.currentDebt > 0) StatusError else MaterialTheme.colorScheme.primary
                                )
                                .padding(12.dp)
                                .testTag("unit_preview_${unit.unitNumber}"),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "واحد ${PersianDateUtil.formatInt(unit.unitNumber)} • ط ${PersianDateUtil.formatInt(unit.floorNumber)}",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = unit.residentName.ifBlank { "واحد خالی" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (unit.currentDebt > 0) formatCurrency(unit.currentDebt) else "تسویه • ${formatAreaDisplay(unit.areaSqm)} م²",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (unit.currentDebt > 0) StatusError else StatusSuccess,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BuildingSpecsOverviewCard(
    building: BuildingEntity?,
    onBuildingSettingsClick: () -> Unit
) {
    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        tier = GlassTier.CARD,
        elevation = 6.dp,
        onClick = onBuildingSettingsClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_building_settings_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Apartment,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "مشخصات ساختمان",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .glassInnerWell(
                            shape = RoundedCornerShape(10.dp),
                            accentTint = MaterialTheme.colorScheme.primary
                        )
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "ویرایش",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            Text(
                text = building?.address?.takeIf { it.isNotBlank() } ?: "آدرس ثبت نشده است",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${PersianDateUtil.formatInt(building?.totalAreaSqm?.takeIf { it > 0.0 }?.toInt() ?: 0)} مترمربع • ${PersianDateUtil.formatInt(building?.totalUnits ?: 0)} واحد",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = when (building?.chargeCalculationType) {
                        "FIXED" -> "شارژ ثابت"
                        "BY_AREA" -> "شارژ متراژی"
                        "BY_PERSON_COUNT" -> "شارژ نفراتی"
                        "COMPOSITE" -> "شارژ ترکیبی"
                        else -> "شارژ متراژی"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun StatCard(
    title: String,
    value: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        tier = GlassTier.CARD,
        accentTint = color,
        elevation = 5.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .glassInnerWell(shape = CircleShape, accentTint = color),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            LiquidGlassAnimatedText(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun QuickActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Column(
        modifier = modifier
            .heightIn(min = 78.dp)
            .pressScaleClickable(
                enabled = enabled,
                pressedScale = 0.935f,
                shape = RoundedCornerShape(20.dp),
                onClick = onClick
            )
            .liquidGlassSurface(
                shape = RoundedCornerShape(20.dp),
                tier = if (enabled) GlassTier.CARD else GlassTier.SUBTLE,
                elevation = if (enabled) 4.dp else 0.dp
            )
            .padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .glassInnerWell(
                    shape = CircleShape,
                    accentTint = if (enabled) MaterialTheme.colorScheme.primary else null
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun StatusBadge(status: String) {
    val statusUpper = status.uppercase()
    val (label, bg, fg) = when {
        statusUpper.contains("SUBMIT") || statusUpper == "REGISTERED" -> Triple("ثبت‌شده", StatusInfo.copy(alpha = 0.14f), StatusInfo)
        statusUpper.contains("PROGRESS") || statusUpper == "IN_PROGRESS" -> Triple("در حال پیگیری", StatusWarning.copy(alpha = 0.15f), StatusWarning)
        statusUpper.contains("RESOLV") || statusUpper == "DONE" -> Triple("انجام‌شده", StatusSuccess.copy(alpha = 0.14f), StatusSuccess)
        statusUpper.contains("REJECT") -> Triple("ردشده", StatusError.copy(alpha = 0.14f), StatusError)
        else -> Triple(status, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg
    ) {
        Text(
            text = label,
            color = fg,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}
