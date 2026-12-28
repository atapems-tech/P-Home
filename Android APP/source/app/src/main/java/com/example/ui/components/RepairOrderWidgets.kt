package com.example.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Elevator
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.FormatPaint
import androidx.compose.material.icons.filled.Garage
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Hvac
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Plumbing
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderStatus
import com.example.data.model.RepairServiceCategory
import com.example.data.model.RepairUrgency
import com.example.ui.theme.OnStatusErrorContainer
import com.example.ui.theme.OnStatusInfoContainer
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusInfoContainer
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarningContainer
import com.example.util.PersianDateUtil
import com.example.util.ServiceSuperappCatalog

@Composable
fun RepairOrderStatusBadge(status: String) {
    val (bg, fg) = when (status.uppercase()) {
        RepairOrderStatus.REQUESTED -> StatusWarningContainer to OnStatusWarningContainer
        RepairOrderStatus.QUOTED, RepairOrderStatus.APPROVED -> StatusInfoContainer to OnStatusInfoContainer
        RepairOrderStatus.DISPATCHED, RepairOrderStatus.IN_PROGRESS -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        RepairOrderStatus.COMPLETED, RepairOrderStatus.PAID -> StatusSuccessContainer to OnStatusSuccessContainer
        RepairOrderStatus.CANCELLED -> StatusErrorContainer to OnStatusErrorContainer
        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(color = bg, shape = RoundedCornerShape(8.dp)) {
        Text(
            text = RepairOrderStatus.persianLabel(status),
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun RepairUrgencyBadge(urgency: String) {
    val (bg, fg) = when (urgency.uppercase()) {
        RepairUrgency.EMERGENCY -> StatusErrorContainer to OnStatusErrorContainer
        RepairUrgency.HIGH -> StatusWarningContainer to OnStatusWarningContainer
        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
        Text(
            text = RepairUrgency.persianLabel(urgency),
            color = fg,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun RepairOrderStepper(status: String, modifier: Modifier = Modifier) {
    val currentStep = RepairOrderStatus.stepIndex(status)
    val labels = listOf("ثبت", "برآورد", "تأیید", "اعزام", "تکمیل")
    if (status.uppercase() == RepairOrderStatus.CANCELLED) {
        Surface(
            color = StatusErrorContainer,
            shape = RoundedCornerShape(10.dp),
            modifier = modifier.fillMaxWidth()
        ) {
            Text(
                text = "این سفارش تعمیر لغو شده است.",
                color = OnStatusErrorContainer,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(10.dp)
            )
        }
        return
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        labels.forEachIndexed { idx, label ->
            val reached = currentStep >= idx
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(if (reached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${idx + 1}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (reached) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = label,
                    fontSize = 10.sp,
                    fontWeight = if (reached) FontWeight.Bold else FontWeight.Normal,
                    color = if (reached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun RepairKpiCard(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = accent)
        }
    }
}

internal fun repairServiceCategoryIcon(category: String): ImageVector = when (category.uppercase()) {
    RepairServiceCategory.ELEVATOR -> Icons.Default.Elevator
    RepairServiceCategory.PLUMBING -> Icons.Default.Plumbing
    RepairServiceCategory.ELECTRICAL -> Icons.Default.ElectricBolt
    RepairServiceCategory.HVAC -> Icons.Default.Hvac
    RepairServiceCategory.PARKING_GATE -> Icons.Default.Garage
    RepairServiceCategory.CLEANING -> Icons.Default.CleaningServices
    RepairServiceCategory.APPLIANCES -> Icons.Default.Kitchen
    RepairServiceCategory.RENOVATION -> Icons.Default.FormatPaint
    RepairServiceCategory.MOVING -> Icons.Default.LocalShipping
    RepairServiceCategory.AUTO_CARE -> Icons.Default.DirectionsCar
    RepairServiceCategory.HEALTH_BEAUTY -> Icons.Default.HealthAndSafety
    RepairServiceCategory.PET_CARE -> Icons.Default.Pets
    RepairServiceCategory.TAILORING_EDU -> Icons.Default.School
    else -> Icons.Default.Build
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SuperappOrderBadgesRow(
    order: RepairOrderEntity,
    modifier: Modifier = Modifier
) {
    val meta = ServiceSuperappCatalog.parseOrderMetadata(order)
    if (!meta.isHandymanBundle && !meta.isInsured && meta.warrantyDays <= 0) return

    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (meta.isHandymanBundle) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.testTag("order_handyman_badge_${order.orderCode}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Handyman,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "آچار فرانسه (${PersianDateUtil.formatInt(meta.bundleItemsCount)} خدمت)",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
        if (meta.isInsured || meta.warrantyDays > 0) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = StatusSuccessContainer.copy(alpha = 0.85f),
                modifier = Modifier.testTag("order_insured_badge_${order.orderCode}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = OnStatusSuccessContainer,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = if (meta.warrantyDays > 0) {
                            "بیمه و ضمانت ${PersianDateUtil.formatInt(meta.warrantyDays)} روزه"
                        } else {
                            "تحت پوشش بیمه کیفیت"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnStatusSuccessContainer
                    )
                }
            }
        }
    }
}

@Composable
fun RepairOrdersDashboardBanner(
    openOrdersCount: Int,
    quotedOrdersCount: Int,
    isManagerMode: Boolean,
    onOpenRepairOrders: () -> Unit,
    onCreateRepairOrder: () -> Unit,
    modifier: Modifier = Modifier,
    createOrderEnabled: Boolean = true,
    onOpenSuperappCatalog: (() -> Unit)? = null
) {
    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        tier = GlassTier.CARD,
        accentTint = MaterialTheme.colorScheme.secondary,
        elevation = 4.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Engineering,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "سوپراپ خدمات و سفارش تعمیرات",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${PersianDateUtil.formatInt(openOrdersCount)} سفارش باز" +
                            if (quotedOrdersCount > 0) " • ${PersianDateUtil.formatInt(quotedOrdersCount)} منتظر تأیید هزینه"
                            else " • ۱۴ دسته خدماتی با بیمه و ضمانت",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenRepairOrders,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag(if (isManagerMode) "manager_dash_open_orders" else "resident_dash_open_orders")
                ) {
                    Text("پیگیری سفارش‌ها", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
                Button(
                    onClick = onCreateRepairOrder,
                    enabled = createOrderEnabled,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag(if (isManagerMode) "manager_dash_create_order" else "resident_dash_create_order")
                ) {
                    Text("ثبت سفارش", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
            }
            if (onOpenSuperappCatalog != null) {
                OutlinedButton(
                    onClick = onOpenSuperappCatalog,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag(if (isManagerMode) "manager_dash_open_superapp_catalog" else "resident_dash_open_superapp_catalog")
                ) {
                    Icon(Icons.Default.Handyman, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("کاتالوگ تصویری خدمات و آچار فرانسه", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
