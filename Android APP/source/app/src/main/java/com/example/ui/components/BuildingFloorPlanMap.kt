package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Elevator
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.OnStatusInfoContainer
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoContainer
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import com.example.ui.viewmodel.CommonZonePresence
import com.example.ui.viewmodel.FloorPresenceSummary
import com.example.ui.viewmodel.PresenceMapSnapshot
import com.example.ui.viewmodel.PresencePin
import com.example.ui.viewmodel.UnitPresenceItem

import com.example.data.repository.UnitDebtSplit
import com.example.util.PersianDateUtil

@Composable
fun BuildingFloorPlanMap(
    snapshot: PresenceMapSnapshot,
    selectedPinId: String?,
    onSelectPin: (PresencePin) -> Unit,
    debtSplits: Map<String, UnitDebtSplit> = emptyMap(),
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .testTag("building_floor_plan_map"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(snapshot.floors, key = { "floor-${it.floorNumber}" }) { floor ->
            FloorSectionCard(
                floor = floor,
                allPins = snapshot.pins,
                debtSplits = debtSplits,
                selectedPinId = selectedPinId,
                onSelectPin = onSelectPin
            )
        }

        item {
            Text(
                text = "بخش‌های عمومی و مشاعات (همکف و زیرزمین)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        items(snapshot.commonZones, key = { it.zoneId }) { zone ->
            CommonZoneCard(
                zone = zone,
                allPins = snapshot.pins,
                selectedPinId = selectedPinId,
                onSelectPin = onSelectPin
            )
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun FloorSectionCard(
    floor: FloorPresenceSummary,
    allPins: List<PresencePin>,
    debtSplits: Map<String, UnitDebtSplit>,
    selectedPinId: String?,
    onSelectPin: (PresencePin) -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("floor_plan_row_${floor.floorNumber}")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "طبقه ${PersianDateUtil.formatInt(floor.floorNumber)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (floor.activeHomesCount > 0) {
                        PresenceMiniPill("${PersianDateUtil.formatInt(floor.activeHomesCount)} خانه فعال", StatusInfoContainer, OnStatusInfoContainer)
                    }
                    if (floor.visitorsCount > 0) {
                        PresenceMiniPill("${PersianDateUtil.formatInt(floor.visitorsCount)} مهمان داخل", StatusWarningContainer, OnStatusWarningContainer)
                    }
                    if (floor.activeTechsCount > 0) {
                        PresenceMiniPill("${PersianDateUtil.formatInt(floor.activeTechsCount)} تعمیرکار فعال", StatusInfoContainer, OnStatusInfoContainer)
                    }
                }
            }

            if (floor.units.isEmpty()) {
                Text(
                    text = "واحدی در این طبقه تعریف نشده است.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    floor.units.forEach { item ->
                        FloorUnitTile(
                            item = item,
                            debtSplit = debtSplits[item.unit.id],
                            allPins = allPins,
                            selectedPinId = selectedPinId,
                            onSelectPin = onSelectPin,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FloorUnitTile(
    item: UnitPresenceItem,
    debtSplit: UnitDebtSplit?,
    allPins: List<PresencePin>,
    selectedPinId: String?,
    onSelectPin: (PresencePin) -> Unit,
    modifier: Modifier = Modifier
) {
    val hasVisitors = item.insideVisitors.isNotEmpty()
    val hasTech = item.assignedTechs.isNotEmpty() || item.activeOrders.isNotEmpty()
    val hasActiveRequest = item.activeRequestCount > 0
    val borderColor = when {
        hasTech -> StatusInfo
        hasActiveRequest -> MaterialTheme.colorScheme.secondary
        hasVisitors -> StatusWarning
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = when {
            hasTech -> StatusInfoContainer.copy(alpha = 0.35f)
            hasActiveRequest -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.38f)
            hasVisitors -> StatusWarningContainer.copy(alpha = 0.35f)
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        border = BorderStroke(1.2.dp, borderColor),
        modifier = modifier
            .heightIn(min = 104.dp)
            .testTag("floor_unit_tile_${item.unit.unitNumber}")
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "واحد ${PersianDateUtil.formatInt(item.unit.unitNumber)}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "${PersianDateUtil.formatInt(item.unit.personCount)} نفر",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = item.unit.residentName,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val areaLabel = formatAreaDisplay(item.unit.areaSqm)
            val occShort = when (debtSplit?.occupancyType) {
                UnitDebtSplit.OCCUPANCY_TENANT -> "مستاجر"
                UnitDebtSplit.OCCUPANCY_VACANT -> "تخلیه"
                else -> "مالک"
            }
            Text(
                text = "$areaLabel متر • $occShort${if ((debtSplit?.parkingCount ?: 0) > 0) " • ${PersianDateUtil.formatInt(debtSplit!!.parkingCount)} پ" else ""}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (debtSplit != null && debtSplit.ownerName.isNotBlank() && debtSplit.ownerName != item.unit.residentName) {
                Text(
                    text = "مالک: ${debtSplit.ownerName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (debtSplit != null && debtSplit.storageUnitNumber.isNotBlank()) {
                Text(
                    text = "انباری: ${debtSplit.storageUnitNumber}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                item.insideVisitors.forEach { visitor ->
                    val pin = allPins.find { it.linkedVisitorLogId == visitor.id }
                    if (pin != null) {
                        val selected = pin.id == selectedPinId
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) StatusWarning else StatusWarningContainer,
                            modifier = Modifier
                                .heightIn(min = 32.dp)
                                .clickable { onSelectPin(pin) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(12.dp))
                                Text(visitor.visitorName, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                }
                item.assignedTechs.forEach { tech ->
                    val pin = allPins.find { it.linkedTechnicianId == tech.id }
                    if (pin != null) {
                        val selected = pin.id == selectedPinId
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) StatusInfo else StatusInfoContainer,
                            modifier = Modifier
                                .heightIn(min = 32.dp)
                                .clickable { onSelectPin(pin) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Default.Engineering, contentDescription = null, modifier = Modifier.size(12.dp))
                                Text(tech.fullName, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                }
                if (item.activeRequestCount > 0) {
                    val activeHomePin = allPins.find { it.id == "active-home-unit-${item.unit.unitNumber}" }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (activeHomePin != null && activeHomePin.id == selectedPinId) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        modifier = Modifier
                            .heightIn(min = 32.dp)
                            .clickable(enabled = activeHomePin != null) {
                                activeHomePin?.let(onSelectPin)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(12.dp))
                            Text("${item.activeRequestCount} نیاز خدماتی", fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CommonZoneCard(
    zone: CommonZonePresence,
    allPins: List<PresencePin>,
    selectedPinId: String?,
    onSelectPin: (PresencePin) -> Unit
) {
    val zoneIcon = when (zone.zoneId) {
        "zone-parking" -> Icons.Default.DirectionsCar
        "zone-elevator-hvac" -> Icons.Default.Elevator
        else -> Icons.Default.MeetingRoom
    }
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(zoneIcon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(zone.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(zone.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (zone.technicians.isEmpty() && zone.visitors.isEmpty()) {
                    PresenceMiniPill("آزاد", StatusSuccessContainer, OnStatusSuccessContainer)
                }
            }
            if (zone.visitors.isNotEmpty() || zone.technicians.isNotEmpty() || zone.activeOrders.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    zone.technicians.forEach { tech ->
                        val pin = allPins.find { it.linkedTechnicianId == tech.id }
                        if (pin != null) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (pin.id == selectedPinId) StatusInfo else StatusInfoContainer,
                                modifier = Modifier
                                    .heightIn(min = 36.dp)
                                    .clickable { onSelectPin(pin) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Text("${tech.fullName} (سرویس‌کار)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    zone.visitors.forEach { visitor ->
                        val pin = allPins.find { it.linkedVisitorLogId == visitor.id }
                        if (pin != null) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (pin.id == selectedPinId) StatusWarning else StatusWarningContainer,
                                modifier = Modifier
                                    .heightIn(min = 36.dp)
                                    .clickable { onSelectPin(pin) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Text("${visitor.visitorName} (واحد ${visitor.unitNumber})", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PresenceMiniPill(text: String, bg: Color, fg: Color) {
    Surface(shape = RoundedCornerShape(8.dp), color = bg) {
        Text(
            text = text,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}
