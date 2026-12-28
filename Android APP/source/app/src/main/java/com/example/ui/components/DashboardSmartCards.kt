package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LocalPhone
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.OnStatusErrorContainer
import com.example.ui.theme.OnStatusInfoContainer
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import com.example.util.PersianDateUtil

@Composable
fun ManagerSmartStatusCard(
    debtorUnitsCount: Int,
    totalOverdueDebt: Long,
    openTicketsCount: Int,
    urgentTicketsCount: Int,
    dueServicesCount: Int,
    expiringWarrantiesCount: Int,
    pendingPaymentsCount: Int,
    formatCurrency: (Long) -> String,
    onOpenFinance: () -> Unit,
    onOpenTickets: () -> Unit,
    modifier: Modifier = Modifier
) {
    val allClear = debtorUnitsCount == 0 && openTicketsCount == 0 && dueServicesCount == 0 && expiringWarrantiesCount == 0 && pendingPaymentsCount == 0

    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        tier = GlassTier.CARD,
        accentTint = if (allClear) StatusSuccess else null,
        elevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("manager_smart_status_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Insights,
                        contentDescription = "خلاصه وضعیت هوشمند",
                        tint = if (allClear) StatusSuccess else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "وضعیت هوشمند ساختمان",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (allClear) StatusSuccessContainer.copy(alpha = 0.85f) else StatusWarningContainer.copy(alpha = 0.85f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        LiquidGlassStatusPulseDot(
                            color = if (allClear) StatusSuccess else StatusWarning,
                            isLive = true,
                            size = 5.dp
                        )
                        Text(
                            text = if (allClear) "همه‌چیز مرتب" else "نیازمند توجه",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (allClear) OnStatusSuccessContainer else OnStatusWarningContainer
                        )
                    }
                }
            }

            if (allClear) {
                Text(
                    text = "بدهکار معوق، خرابی باز، سرویس نزدیک موعد یا گارانتی در حال انقضا وجود ندارد.",
                    style = MaterialTheme.typography.bodySmall,
                    color = OnStatusSuccessContainer
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SmartStatTile(
                        icon = Icons.Default.WarningAmber,
                        label = "واحد بدهکار",
                        value = "${PersianDateUtil.formatInt(debtorUnitsCount)} واحد",
                        subValue = if (totalOverdueDebt > 0L) formatCurrency(totalOverdueDebt) else "بدون بدهی",
                        bg = if (debtorUnitsCount > 0) StatusErrorContainer else StatusSuccessContainer,
                        fg = if (debtorUnitsCount > 0) OnStatusErrorContainer else OnStatusSuccessContainer,
                        onClick = onOpenFinance,
                        modifier = Modifier.weight(1f)
                    )
                    SmartStatTile(
                        icon = Icons.Default.Build,
                        label = "کارهای باز",
                        value = "${PersianDateUtil.formatInt(openTicketsCount)} مورد",
                        subValue = if (urgentTicketsCount > 0) "${PersianDateUtil.formatInt(urgentTicketsCount)} فوری" else "عادی",
                        bg = if (urgentTicketsCount > 0) StatusWarningContainer else StatusInfoContainer,
                        fg = if (urgentTicketsCount > 0) OnStatusWarningContainer else OnStatusInfoContainer,
                        onClick = onOpenTickets,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SmartStatTile(
                        icon = Icons.Default.EventRepeat,
                        label = "سرویس‌های نزدیک/معوق",
                        value = "${PersianDateUtil.formatInt(dueServicesCount)} مورد",
                        subValue = "مشاهده تقویم شمسی",
                        bg = if (dueServicesCount > 0) StatusWarningContainer else MaterialTheme.colorScheme.surfaceVariant,
                        fg = if (dueServicesCount > 0) OnStatusWarningContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = onOpenTickets,
                        modifier = Modifier.weight(1f)
                    )
                    SmartStatTile(
                        icon = Icons.Default.VerifiedUser,
                        label = "گارانتی نزدیک پایان",
                        value = "${PersianDateUtil.formatInt(expiringWarrantiesCount)} قطعه",
                        subValue = if (pendingPaymentsCount > 0) "${PersianDateUtil.formatInt(pendingPaymentsCount)} فیش منتظر تأیید" else "ثبت و پیگیری",
                        bg = if (expiringWarrantiesCount > 0) StatusErrorContainer else MaterialTheme.colorScheme.surfaceVariant,
                        fg = if (expiringWarrantiesCount > 0) OnStatusErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = onOpenTickets,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SmartStatTile(
    icon: ImageVector,
    label: String,
    value: String,
    subValue: String,
    bg: Color,
    fg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    androidx.compose.foundation.layout.Box(
        modifier = modifier
            .heightIn(min = 66.dp)
            .pressScaleClickable(
                pressedScale = 0.95f,
                shape = RoundedCornerShape(14.dp)
            ) { onClick() }
            .glassInnerWell(
                shape = RoundedCornerShape(14.dp),
                accentTint = fg
            )
    ) {
        Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
                Text(text = label, fontSize = 10.sp, color = fg.copy(alpha = 0.9f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(text = value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(text = subValue, fontSize = 10.sp, color = fg.copy(alpha = 0.78f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun ResidentQuickAccessGridCard(
    canPerformUnitActions: Boolean,
    openTicketsCount: Int,
    onNewPaymentClick: () -> Unit,
    onNewTicketClick: () -> Unit,
    onOpenMaintenanceClick: () -> Unit,
    onOpenStatementClick: (() -> Unit)?,
    onOpenEmergencyContactsClick: (() -> Unit)?,
    onOpenMessagesClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        tier = GlassTier.CARD,
        elevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("resident_quick_access_grid_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "دسترسی سریع ساکن",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ResidentActionTile(
                    icon = Icons.Default.AddCard,
                    label = "ثبت فیش شارژ",
                    containerColor = StatusSuccessContainer,
                    contentColor = OnStatusSuccessContainer,
                    enabled = canPerformUnitActions,
                    onClick = onNewPaymentClick,
                    modifier = Modifier.weight(1f).testTag("resident_quick_pay")
                )
                ResidentActionTile(
                    icon = Icons.Default.Handyman,
                    label = "گزارش خرابی",
                    containerColor = StatusWarningContainer,
                    contentColor = OnStatusWarningContainer,
                    enabled = canPerformUnitActions,
                    onClick = onNewTicketClick,
                    modifier = Modifier.weight(1f).testTag("resident_quick_ticket")
                )
                ResidentActionTile(
                    icon = Icons.Default.EventRepeat,
                    label = if (openTicketsCount > 0) "تعمیرات (${PersianDateUtil.formatInt(openTicketsCount)})" else "سرویس و گارانتی",
                    containerColor = StatusInfoContainer,
                    contentColor = OnStatusInfoContainer,
                    enabled = true,
                    onClick = onOpenMaintenanceClick,
                    modifier = Modifier.weight(1f).testTag("resident_quick_services")
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ResidentActionTile(
                    icon = Icons.Default.Receipt,
                    label = "صورت‌حساب",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    enabled = onOpenStatementClick != null,
                    onClick = { onOpenStatementClick?.invoke() },
                    modifier = Modifier.weight(1f)
                )
                ResidentActionTile(
                    icon = Icons.Default.Forum,
                    label = "پیام به مدیر",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    enabled = true,
                    onClick = onOpenMessagesClick,
                    modifier = Modifier.weight(1f)
                )
                ResidentActionTile(
                    icon = Icons.Default.LocalPhone,
                    label = "تماس اضطراری",
                    containerColor = StatusErrorContainer,
                    contentColor = OnStatusErrorContainer,
                    enabled = onOpenEmergencyContactsClick != null,
                    onClick = { onOpenEmergencyContactsClick?.invoke() },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ResidentActionTile(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    androidx.compose.foundation.layout.Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 70.dp)
            .pressScaleClickable(
                enabled = enabled,
                pressedScale = 0.935f,
                shape = RoundedCornerShape(14.dp),
                onClick = onClick
            )
            .glassInnerWell(
                shape = RoundedCornerShape(14.dp),
                accentTint = if (enabled) contentColor else null
            )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) contentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(21.dp)
            )
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
