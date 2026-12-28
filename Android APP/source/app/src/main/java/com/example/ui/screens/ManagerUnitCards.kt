package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.data.model.UnitEntity
import com.example.data.repository.UnitDebtSplit
import com.example.ui.components.GlassTier
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.formatAreaDisplay
import com.example.ui.components.glassInnerWell
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.util.PersianDateUtil

internal fun occupancyLabelOf(split: UnitDebtSplit?): String = when (split?.occupancyType) {
    UnitDebtSplit.OCCUPANCY_TENANT -> "اجاره‌ای (مستاجر)"
    UnitDebtSplit.OCCUPANCY_VACANT -> "تخلیه"
    else -> "مالک ساکن"
}

@Composable
internal fun UnitDetailPane(
    unit: UnitEntity?,
    debtSplit: UnitDebtSplit? = null,
    formatCurrency: (Long) -> String,
    formatMonthlyCharge: (UnitEntity) -> String,
    onEditUnit: () -> Unit = {},
    onViewAsResident: () -> Unit,
    onOpenStatement: (() -> Unit)? = null,
    onOpenHandover: (() -> Unit)? = null,
    allowUserSwitching: Boolean = BuildConfig.DEBUG,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(
        shape = RoundedCornerShape(24.dp),
        tier = GlassTier.DENSE,
        elevation = 8.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        if (unit == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.empty_units_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Apartment,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "پرونده واحد ${PersianDateUtil.formatInt(unit.unitNumber)}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                DetailStatRow("وضعیت سکونت", occupancyLabelOf(debtSplit))
                DetailStatRow("نام ساکن فعلی", unit.residentName.ifBlank { "واحد خالی" })
                DetailStatRow("تلفن ساکن", PersianDateUtil.toPersianDigits(unit.residentPhone.ifBlank { "ثبت نشده" }))
                if (debtSplit != null && debtSplit.ownerName.isNotBlank()) {
                    DetailStatRow(
                        "مالک واحد",
                        buildString {
                            append(debtSplit.ownerName)
                            if (debtSplit.ownershipSharePercent != 100.0) {
                                append(" (${formatAreaDisplay(debtSplit.ownershipSharePercent)}٪)")
                            }
                        }
                    )
                }
                if (debtSplit != null && debtSplit.ownerPhone.isNotBlank()) {
                    DetailStatRow("موبایل مالک", PersianDateUtil.toPersianDigits(debtSplit.ownerPhone))
                }
                if (debtSplit != null && debtSplit.ownerNationalId.isNotBlank()) {
                    DetailStatRow("کد ملی مالک", PersianDateUtil.toPersianDigits(debtSplit.ownerNationalId))
                }
                DetailStatRow(
                    "طبقه / متراژ",
                    "طبقه ${PersianDateUtil.formatInt(unit.floorNumber)} • ${formatAreaDisplay(unit.areaSqm)} مترمربع"
                )
                DetailStatRow("تعداد ساکنان", "${PersianDateUtil.formatInt(unit.personCount)} نفر")
                if (debtSplit != null && (debtSplit.parkingCount > 0 || debtSplit.storageUnitNumber.isNotBlank())) {
                    DetailStatRow(
                        "پارکینگ / انباری",
                        "${PersianDateUtil.formatInt(debtSplit.parkingCount)} پارکینگ${if (debtSplit.storageUnitNumber.isNotBlank()) " • انباری ${debtSplit.storageUnitNumber}" else ""}"
                    )
                }
                DetailStatRow("شارژ ماهانه", formatMonthlyCharge(unit))
                DetailStatRow(
                    label = if (unit.currentDebt >= 0) "بدهی جاری" else "بستانکاری",
                    value = if (unit.currentDebt == 0L) "تسویه شده" else formatCurrency(kotlin.math.abs(unit.currentDebt))
                )
                if (debtSplit != null && (debtSplit.ownerDebt > 0L || debtSplit.tenantDebt > 0L)) {
                    DetailStatRow("سهم مالک / مستاجر", "${formatCurrency(debtSplit.ownerDebt)} / ${formatCurrency(debtSplit.tenantDebt)}")
                }
                if (debtSplit != null && debtSplit.notes.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = debtSplit.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onEditUnit,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_detail_edit_unit")
                ) {
                    Icon(imageVector = Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("ویرایش پرونده و مشخصات مالک", fontWeight = FontWeight.Bold)
                }
                if (onOpenStatement != null || onOpenHandover != null) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (onOpenStatement != null) {
                            OutlinedButton(
                                onClick = onOpenStatement,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_detail_unit_statement")
                            ) {
                                Text("صورت‌حساب ماهانه", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (onOpenHandover != null) {
                            OutlinedButton(
                                onClick = onOpenHandover,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_detail_unit_handover")
                            ) {
                                Text("چک‌لیست تحویل", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                if (allowUserSwitching) {
                    Button(
                        onClick = onViewAsResident,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("مشاهده پنل ساکن این واحد", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailStatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.padding(end = 8.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UnitItemCard(
    unit: UnitEntity,
    debtSplit: UnitDebtSplit? = null,
    isSelected: Boolean = false,
    formatCurrency: (Long) -> String,
    formatMonthlyCharge: (UnitEntity) -> String,
    onClick: () -> Unit = {},
    onEditUnit: () -> Unit = {},
    onViewAsResident: () -> Unit,
    onOpenStatement: (() -> Unit)? = null,
    onOpenHandover: (() -> Unit)? = null,
    allowUserSwitching: Boolean = BuildConfig.DEBUG
) {
    val statusUpper = unit.membershipStatus.uppercase()
    val statusColor = when (statusUpper) {
        "ACTIVE", "APPROVED" -> StatusSuccess
        "PENDING" -> StatusWarning
        else -> StatusError
    }
    val statusLabel = when (statusUpper) {
        "ACTIVE", "APPROVED" -> "فعال"
        "PENDING" -> "در انتظار"
        else -> "معلق"
    }

    com.example.ui.components.LiquidGlassCard(
        shape = RoundedCornerShape(20.dp),
        tier = com.example.ui.components.GlassTier.CARD,
        accentTint = if (isSelected) MaterialTheme.colorScheme.primary else null,
        elevation = if (isSelected) 7.dp else 4.dp,
        pressScale = 0.975f,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("unit_item_${unit.unitNumber}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .glassInnerWell(
                                shape = CircleShape,
                                accentTint = MaterialTheme.colorScheme.primary
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = PersianDateUtil.formatInt(unit.unitNumber),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = unit.residentName.ifBlank { "واحد خالی" },
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                        Text(
                            text = "طبقه ${PersianDateUtil.formatInt(unit.floorNumber)} • ${formatAreaDisplay(unit.areaSqm)} متر • ${PersianDateUtil.formatInt(unit.personCount)} نفر",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = statusLabel,
                        color = statusColor,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Owner, Occupancy, Parking & Storage Meta Pills
            if (debtSplit != null && debtSplit.hasOwnerProfile()) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val occColor = when (debtSplit.occupancyType) {
                        UnitDebtSplit.OCCUPANCY_TENANT -> StatusInfo
                        UnitDebtSplit.OCCUPANCY_VACANT -> StatusWarning
                        else -> MaterialTheme.colorScheme.primary
                    }
                    UnitMetaPill(
                        text = occupancyLabelOf(debtSplit),
                        bg = occColor.copy(alpha = 0.12f),
                        fg = occColor
                    )
                    if (debtSplit.ownerName.isNotBlank() && debtSplit.ownerName != unit.residentName) {
                        UnitMetaPill(
                            text = "مالک: ${debtSplit.ownerName}",
                            icon = Icons.Default.Person,
                            bg = MaterialTheme.colorScheme.surfaceVariant,
                            fg = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (debtSplit.parkingCount > 0) {
                        UnitMetaPill(
                            text = "${PersianDateUtil.formatInt(debtSplit.parkingCount)} پارکینگ",
                            icon = Icons.Default.DirectionsCar,
                            bg = MaterialTheme.colorScheme.surfaceVariant,
                            fg = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (debtSplit.storageUnitNumber.isNotBlank()) {
                        UnitMetaPill(
                            text = "انباری ${debtSplit.storageUnitNumber}",
                            icon = Icons.Default.Inventory2,
                            bg = MaterialTheme.colorScheme.surfaceVariant,
                            fg = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(text = "شارژ ماهانه:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = formatMonthlyCharge(unit),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (unit.currentDebt > 0) "بدهی جاری:" else if (unit.currentDebt < 0) "بستانکاری:" else "وضعیت حساب:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (unit.currentDebt == 0L) "تسویه شده" else formatCurrency(kotlin.math.abs(unit.currentDebt)),
                        fontWeight = FontWeight.Bold,
                        color = if (unit.currentDebt > 0) StatusError else if (unit.currentDebt < 0) StatusSuccess else MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            if (debtSplit != null && (debtSplit.ownerDebt > 0L || debtSplit.tenantDebt > 0L)) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (debtSplit.ownerDebt > 0L) {
                        UnitMetaPill(
                            text = "سهم مالک: ${formatCurrency(debtSplit.ownerDebt)}",
                            bg = StatusError.copy(alpha = 0.08f),
                            fg = StatusError
                        )
                    }
                    if (debtSplit.tenantDebt > 0L) {
                        UnitMetaPill(
                            text = "سهم مستاجر: ${formatCurrency(debtSplit.tenantDebt)}",
                            bg = StatusWarning.copy(alpha = 0.12f),
                            fg = StatusWarning
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(imageVector = Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = PersianDateUtil.toPersianDigits(unit.residentPhone.ifBlank { "-" }),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onEditUnit,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_edit_unit_${unit.unitNumber}")
                ) {
                    Icon(imageVector = Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("ویرایش پرونده", fontSize = 11.sp)
                }
                if (allowUserSwitching) {
                    OutlinedButton(
                        onClick = onViewAsResident,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_view_resident_${unit.unitNumber}")
                    ) {
                        Icon(imageVector = Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("نمای ساکن", fontSize = 11.sp)
                    }
                }
            }
            if (onOpenStatement != null || onOpenHandover != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onOpenStatement != null) {
                        OutlinedButton(
                            onClick = onOpenStatement,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_units_statement_${unit.unitNumber}")
                        ) {
                            Text("صورت‌حساب ماهانه", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (onOpenHandover != null) {
                        OutlinedButton(
                            onClick = onOpenHandover,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_unit_handover_${unit.unitNumber}")
                        ) {
                            Text("چک‌لیست تحویل", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UnitMetaPill(
    text: String,
    bg: Color,
    fg: Color,
    icon: ImageVector? = null
) {
    Surface(shape = RoundedCornerShape(8.dp), color = bg) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(12.dp))
            }
            Text(
                text = text,
                color = fg,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}
