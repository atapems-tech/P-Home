package com.example.ui.components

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Handyman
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.RepairOrderEntity
import com.example.ui.screens.StatusBadge
import com.example.ui.theme.OnStatusInfoContainer
import com.example.ui.theme.StatusInfoContainer
import com.example.util.PersianDateUtil
import com.example.util.TicketingIntelligenceEngine

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ManagerTicketsListColumn(
    tickets: List<MaintenanceTicketEntity>,
    ordersByTicketId: Map<String, RepairOrderEntity>,
    selectedTicketId: String?,
    onSelectTicket: (MaintenanceTicketEntity) -> Unit,
    onReviewTicket: (MaintenanceTicketEntity) -> Unit,
    onConvertTicketToOrder: (MaintenanceTicketEntity) -> Unit,
    onManageLinkedOrder: (RepairOrderEntity) -> Unit,
    remainingCount: Int = 0,
    onLoadMore: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(top = 4.dp, bottom = 80.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (tickets.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.empty_tickets_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 20.dp)
                )
            }
        } else {
            items(tickets, key = { it.id }) { ticket ->
                val isSelected = ticket.id == selectedTicketId
                val linkedOrder = ordersByTicketId[ticket.id]
                val sla = TicketingIntelligenceEngine.evaluateTicketSla(ticket)

                LiquidGlassCard(
                    shape = RoundedCornerShape(20.dp),
                    tier = GlassTier.CARD,
                    accentTint = if (isSelected) MaterialTheme.colorScheme.primary else null,
                    elevation = if (isSelected) 7.dp else 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectTicket(ticket) }
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = ticket.title,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 2,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            StatusBadge(ticket.status)
                        }

                        TicketStatusTimeline(status = ticket.status)

                        androidx.compose.foundation.layout.FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SlaEvaluationBadge(sla = sla)
                            TicketEndorsementBadge(
                                supporterCount = ticket.supporterCount,
                                supporterUnitsCsv = ticket.supporterUnitsCsv
                            )
                        }

                        Text(
                            text = "واحد ${PersianDateUtil.formatInt(ticket.unitNumber)} (${ticket.residentName}) | ${ticketPriorityLabel(ticket.priority)} | تاریخ: ${PersianDateUtil.toPersianDigits(ticket.createdDate)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )

                        Text(
                            text = ticket.description,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 3,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )

                        if (ticket.attachmentImageUrl.isNotBlank()) {
                            TicketAttachmentThumbnail(uriString = ticket.attachmentImageUrl)
                        }

                        if (linkedOrder != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .glassInnerWell(
                                        shape = RoundedCornerShape(10.dp),
                                        accentTint = OnStatusInfoContainer
                                    )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(14.dp), tint = OnStatusInfoContainer)
                                    Text(
                                        text = "متصل به سفارش ${linkedOrder.orderCode}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = OnStatusInfoContainer,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        if (ticket.managerResponse.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .glassInnerWell(
                                        shape = RoundedCornerShape(10.dp),
                                        accentTint = MaterialTheme.colorScheme.primary
                                    )
                            ) {
                                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.Top) {
                                    Icon(
                                        imageVector = Icons.Default.ChatBubbleOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "پاسخ مدیر: ${ticket.managerResponse}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 3,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onReviewTicket(ticket) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("پاسخ و وضعیت", fontSize = 11.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            }
                            if (linkedOrder != null) {
                                Button(
                                    onClick = { onManageLinkedOrder(linkedOrder) },
                                    modifier = Modifier
                                        .weight(1.1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("open_linked_order_${ticket.id}")
                                ) {
                                    Text("پیگیری ${linkedOrder.orderCode}", fontSize = 11.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                }
                            } else {
                                Button(
                                    onClick = { onConvertTicketToOrder(ticket) },
                                    modifier = Modifier
                                        .weight(1.1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("convert_ticket_button_${ticket.id}")
                                ) {
                                    Text("تبدیل به سفارش", fontSize = 11.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
            if (remainingCount > 0) {
                item(key = "manager_tickets_load_more") {
                    OutlinedButton(
                        onClick = onLoadMore,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("manager_tickets_load_more_button")
                    ) {
                        Text(
                            text = "نمایش بیشتر (${PersianDateUtil.formatInt(remainingCount)} گزارش دیگر)",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ManagerTicketDetailPane(
    ticket: MaintenanceTicketEntity?,
    linkedOrder: RepairOrderEntity?,
    onReviewTicket: (MaintenanceTicketEntity) -> Unit,
    onConvertTicketToOrder: (MaintenanceTicketEntity) -> Unit,
    onManageLinkedOrder: (RepairOrderEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        tier = GlassTier.CARD,
        elevation = 6.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        if (ticket == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.empty_tickets_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            val sla = TicketingIntelligenceEngine.evaluateTicketSla(ticket)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(imageVector = Icons.Default.Handyman, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = ticket.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                    StatusBadge(ticket.status)
                }
                TicketStatusTimeline(status = ticket.status)
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SlaEvaluationBadge(sla = sla)
                    TicketEndorsementBadge(
                        supporterCount = ticket.supporterCount,
                        supporterUnitsCsv = ticket.supporterUnitsCsv
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Text(
                    text = "واحد ${PersianDateUtil.formatInt(ticket.unitNumber)} (${ticket.residentName}) • تاریخ ثبت: ${PersianDateUtil.toPersianDigits(ticket.createdDate)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                Text(
                    text = ticket.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (ticket.attachmentImageUrl.isNotBlank()) {
                    TicketAttachmentThumbnail(uriString = ticket.attachmentImageUrl)
                }
                if (ticket.managerResponse.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .glassInnerWell(
                                shape = RoundedCornerShape(12.dp),
                                accentTint = MaterialTheme.colorScheme.primary
                            )
                    ) {
                        Text(
                            text = "پاسخ ثبت‌شده مدیر:\n${ticket.managerResponse}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                Button(
                    onClick = { onReviewTicket(ticket) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text("ثبت پاسخ یا تغییر وضعیت تیکت", fontWeight = FontWeight.Bold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
                if (linkedOrder != null) {
                    OutlinedButton(
                        onClick = { onManageLinkedOrder(linkedOrder) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text("مدیریت سفارش تعمیر ${linkedOrder.orderCode}", fontWeight = FontWeight.Bold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                } else {
                    OutlinedButton(
                        onClick = { onConvertTicketToOrder(ticket) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text("تبدیل به سفارش تعمیر و اعزام", fontWeight = FontWeight.Bold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
