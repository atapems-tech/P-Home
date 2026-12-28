package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderScope
import com.example.data.model.RepairOrderStatus
import com.example.data.model.RepairServiceCategory
import com.example.data.model.TechnicianNotificationEntity
import com.example.data.model.TechnicianOfferStatus
import com.example.ui.theme.OnStatusErrorContainer
import com.example.ui.theme.OnStatusInfoContainer
import com.example.ui.theme.OnStatusSolid
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusInfoContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessAction
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import com.example.util.PersianDateUtil
import com.example.util.TicketingIntelligenceEngine

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TechnicianLiveOfferCard(
    offer: TechnicianNotificationEntity,
    linkedOrder: RepairOrderEntity?,
    formatCurrency: (Long) -> String,
    onAcceptOffer: (etaSlot: String) -> Unit,
    onDeclineOffer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val etaOptions = remember(offer.preferredTimeSlot) {
        listOf(
            "فوری (تا ۴۵ دقیقه آینده)",
            offer.preferredTimeSlot.ifBlank { "صبح (۹ تا ۱۳)" },
            "عصر امروز (۱۶ تا ۲۰)"
        ).distinct()
    }
    var selectedEta by remember(offer.id) { mutableStateOf(etaOptions.first()) }
    val orderDescription = linkedOrder?.description.orEmpty()

    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        tier = GlassTier.DENSE,
        accentTint = StatusWarning,
        elevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("tech_live_offer_${offer.orderCode}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = StatusWarningContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = OnStatusWarningContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "پیشنهاد فوری کار • ${offer.orderCode}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = OnStatusWarningContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                RepairUrgencyBadge(offer.urgency)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .glassInnerWell(shape = RoundedCornerShape(12.dp), accentTint = MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = repairServiceCategoryIcon(offer.serviceCategory),
                        contentDescription = RepairServiceCategory.persianLabel(offer.serviceCategory),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = offer.orderTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "حیطه: ${RepairServiceCategory.persianLabel(offer.serviceCategory)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            val offerCatMeta = com.example.util.ServiceSuperappCatalog.categoryMeta(offer.serviceCategory)
            val isHandymanOffer = orderDescription.contains("آچار فرانسه")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (isHandymanOffer) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = "آچار فرانسه (چندخدمتی)",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (offerCatMeta.isInsured) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = com.example.ui.theme.StatusSuccessContainer.copy(alpha = 0.8f)
                    ) {
                        Text(
                            text = "بیمه و ضمانت ${PersianDateUtil.formatInt(offerCatMeta.warrantyDays)} روزه",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = com.example.ui.theme.OnStatusSuccessContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (orderDescription.isNotBlank()) {
                Text(
                    text = orderDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassInnerWell(shape = RoundedCornerShape(14.dp), accentTint = MaterialTheme.colorScheme.primary)
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Apartment,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${RepairOrderScope.persianLabel(offer.scope)} • واحد ${PersianDateUtil.formatInt(offer.unitNumber)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "بازه درخواستی: ${PersianDateUtil.toPersianDigits(offer.preferredTimeSlot)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (offer.estimatedCost > 0L) {
                            Text(
                                text = "برآورد: ${formatCurrency(offer.estimatedCost)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = StatusSuccess,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Text(
                text = "انتخاب زمان حضور شما (اعلام به مدیر و ساکن):",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                etaOptions.forEach { slot ->
                    FilterChip(
                        selected = selectedEta == slot,
                        onClick = { selectedEta = slot },
                        label = { Text(PersianDateUtil.toPersianDigits(slot)) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDeclineOffer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.9f)
                        .heightIn(min = 48.dp)
                        .testTag("tech_decline_offer_${offer.orderCode}")
                ) {
                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("رد پیشنهاد", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = { onAcceptOffer(selectedEta) },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StatusSuccessAction,
                        contentColor = OnStatusSolid
                    ),
                    modifier = Modifier
                        .weight(1.4f)
                        .heightIn(min = 48.dp)
                        .testTag("tech_accept_offer_${offer.orderCode}")
                ) {
                    Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("قبول سفارش و اعزام", fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TechnicianActiveJobCard(
    order: RepairOrderEntity,
    formatCurrency: (Long) -> String,
    onStartWork: () -> Unit,
    onOpenCompleteInvoice: () -> Unit,
    onNavigateToBuilding: (() -> Unit)? = null,
    jobPhotoSet: com.example.data.repository.RepairJobPhotoSet? = null,
    onSaveJobPhoto: ((isBefore: Boolean, uriString: String) -> Unit)? = null,
    onAddWarrantyClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isDone = order.status in setOf(RepairOrderStatus.COMPLETED, RepairOrderStatus.PAID)
    val governance = LocalDataGovernanceContext.current
    val msgCount = governance.orderMessageCounts[order.id] ?: 0
    val unreadCount = governance.unreadCountForOrder(order.id)
    val awaitingReply = unreadCount == 0 && governance.isOrderAwaitingReply(order.id)
    val cardAccent = when {
        unreadCount > 0 -> MaterialTheme.colorScheme.primary
        awaitingReply -> StatusWarning
        isDone -> StatusSuccess
        else -> null
    }

    LiquidGlassCard(
        shape = RoundedCornerShape(20.dp),
        tier = GlassTier.DENSE,
        accentTint = cardAccent,
        elevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("tech_active_job_${order.orderCode}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${order.orderCode} • ${order.title}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                RepairOrderStatusBadge(order.status)
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                RepairUrgencyBadge(order.urgency)
                SlaEvaluationBadge(sla = TicketingIntelligenceEngine.evaluateRepairOrderSla(order))
                if (unreadCount > 0) {
                    UnreadChatBadge(
                        count = unreadCount,
                        modifier = Modifier.testTag("tech_job_header_unread_${order.orderCode}")
                    )
                } else if (awaitingReply) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = StatusWarning.copy(alpha = 0.16f),
                        modifier = Modifier.testTag("tech_order_awaiting_reply_${order.orderCode}")
                    ) {
                        Text(
                            text = "در انتظار پاسخ",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = StatusWarning,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            SuperappOrderBadgesRow(order = order)

            Text(
                text = "${RepairServiceCategory.persianLabel(order.serviceCategory)} • ${RepairOrderScope.persianLabel(order.scope)} • واحد ${PersianDateUtil.formatInt(order.unitNumber)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            if (order.description.isNotBlank()) {
                Text(
                    text = order.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (order.scheduledDate.isNotBlank()) {
                Text(
                    text = "زمان هماهنگ‌شده اعزام: ${PersianDateUtil.toPersianDigits(order.scheduledDate)}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (order.partsSummary.isNotBlank()) {
                Text(
                    text = "شرح قطعات/کار: ${order.partsSummary}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val displayAmount = if (order.finalCost > 0) order.finalCost else order.estimatedCost
            if (displayAmount > 0) {
                Text(
                    text = "مبلغ ${if (order.finalCost > 0) "نهایی" else "برآورد"}: ${formatCurrency(displayAmount)}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = StatusSuccess
                )
            }

            if (onSaveJobPhoto != null) {
                TechnicianBeforeAfterPhotosRow(
                    orderId = order.id,
                    photoSet = jobPhotoSet,
                    onPhotoPicked = onSaveJobPhoto
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (!isDone && order.status != RepairOrderStatus.CANCELLED) {
                if (onNavigateToBuilding != null || onAddWarrantyClick != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (onNavigateToBuilding != null) {
                            OutlinedButton(
                                onClick = onNavigateToBuilding,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("tech_navigate_job_${order.orderCode}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Navigation,
                                    contentDescription = "مسیریابی تا ساختمان",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("مسیریابی", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (onAddWarrantyClick != null) {
                            OutlinedButton(
                                onClick = onAddWarrantyClick,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("tech_add_warranty_${order.orderCode}")
                            ) {
                                Text("ثبت گارانتی قطعه", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // Always keep order chat accessible (including post-completion for warranty/settlement follow-ups)
            OutlinedButton(
                onClick = { governance.onOpenOrderChat(order) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("tech_open_order_chat_${order.orderCode}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (msgCount > 0) {
                            "گفتگوی داخل سفارش (${PersianDateUtil.formatInt(msgCount)})"
                        } else {
                            "گفتگوی امن با ساکن / مدیر"
                        },
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    UnreadChatBadge(
                        count = unreadCount,
                        modifier = Modifier.testTag("tech_order_unread_badge_${order.orderCode}")
                    )
                }
            }

            if (!isDone && order.status != RepairOrderStatus.CANCELLED) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (order.status == RepairOrderStatus.DISPATCHED) {
                        OutlinedButton(
                            onClick = onStartWork,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("tech_start_job_${order.orderCode}")
                        ) {
                            Text("شروع تعمیر در محل", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Button(
                        onClick = onOpenCompleteInvoice,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1.2f)
                            .heightIn(min = 48.dp)
                            .testTag("tech_complete_job_${order.orderCode}")
                    ) {
                        Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("تکمیل و ثبت فاکتور", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            } else if (isDone && onAddWarrantyClick != null) {
                OutlinedButton(
                    onClick = onAddWarrantyClick,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("tech_add_warranty_${order.orderCode}")
                ) {
                    Text("ثبت گارانتی قطعات تعویض‌شده", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
fun TechnicianOfferHistoryRow(offer: TechnicianNotificationEntity) {
    val (bg, fg) = when (offer.status.uppercase()) {
        TechnicianOfferStatus.ACCEPTED -> StatusSuccessContainer to OnStatusSuccessContainer
        TechnicianOfferStatus.DECLINED -> StatusErrorContainer to OnStatusErrorContainer
        TechnicianOfferStatus.EXPIRED -> StatusInfoContainer to OnStatusInfoContainer
        else -> StatusWarningContainer to OnStatusWarningContainer
    }
    LiquidGlassCard(
        shape = RoundedCornerShape(16.dp),
        tier = GlassTier.SUBTLE,
        elevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = "${offer.orderCode} • ${offer.orderTitle}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${RepairServiceCategory.persianLabel(offer.serviceCategory)} • واحد ${PersianDateUtil.formatInt(offer.unitNumber)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(color = bg, shape = RoundedCornerShape(8.dp)) {
                Text(
                    text = TechnicianOfferStatus.persianLabel(offer.status),
                    color = fg,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
fun TechnicianCompleteInvoiceDialog(
    order: RepairOrderEntity,
    onDismiss: () -> Unit,
    onConfirmComplete: (finalCost: Long, partsSummary: String, note: String) -> Unit
) {
    var finalCostText by remember(order.id) {
        val base = if (order.finalCost > 0) order.finalCost else order.estimatedCost
        mutableStateOf(if (base > 0) base.toString() else "")
    }
    var partsSummary by remember(order.id) { mutableStateOf(order.partsSummary) }
    var note by remember(order.id) { mutableStateOf("") }
    val finalCost = PersianDateUtil.toLatinDigits(finalCostText).filter { it.isDigit() }.toLongOrNull() ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StatusSuccess)
                Text("گزارش پایان تعمیر (${order.orderCode})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (order.title.isNotBlank()) {
                    Text(
                        text = order.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (order.estimatedCost > 0L) {
                    Text(
                        text = "برآورد اولیه سفارش: ${PersianDateUtil.formatCurrencyToman(order.estimatedCost)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                MoneyAmountTextField(
                    value = finalCostText,
                    onValueChange = { finalCostText = it },
                    label = { Text("مبلغ نهایی اجرت و قطعات (تومان) *") },
                    modifier = Modifier.testTag("tech_complete_cost_input")
                )
                OutlinedTextField(
                    value = partsSummary,
                    onValueChange = { partsSummary = it },
                    label = { Text("قطعات تعویضی و شرح کار انجام‌شده *") },
                    minLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tech_complete_parts_input")
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("توضیحات تکمیلی برای مدیر") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmComplete(finalCost, partsSummary.trim(), note.trim()) },
                enabled = finalCost > 0L && partsSummary.isNotBlank(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("tech_confirm_complete_button")
            ) {
                Text("ثبت پایان کار")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("انصراف")
            }
        }
    )
}
