package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderScope
import com.example.data.model.RepairOrderStatus
import com.example.data.model.RepairServiceCategory
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusWarning

@Composable
fun ResidentRepairOrderDialog(
    order: RepairOrderEntity,
    formatCurrency: (Long) -> String,
    onDismiss: () -> Unit,
    onApproveQuote: () -> Unit,
    onCancelOrder: (reason: String) -> Unit,
    onSubmitFeedback: (rating: Int, feedback: String) -> Unit
) {
    var rating by remember(order.id) { mutableIntStateOf(if (order.residentRating > 0) order.residentRating else 5) }
    var feedbackText by remember(order.id) { mutableStateOf(order.residentFeedback) }
    val statusUpper = order.status.uppercase()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "${order.orderCode} • ${order.title}", fontWeight = FontWeight.Bold)
                    Text(
                        text = "${RepairServiceCategory.persianLabel(order.serviceCategory)} • ${RepairOrderScope.persianLabel(order.scope)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                RepairOrderStatusBadge(order.status)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RepairOrderStepper(order.status)

                if (order.description.isNotBlank()) {
                    Text(text = order.description, style = MaterialTheme.typography.bodySmall)
                }

                if (order.vendorCompany.isNotBlank() || order.technicianName.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (order.vendorCompany.isNotBlank()) {
                                Text("مجری: ${order.vendorCompany}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            }
                            if (order.technicianName.isNotBlank()) {
                                val governance = LocalDataGovernanceContext.current
                                val phoneEval = governance.evaluateOrderTechPhone(order)
                                val displayPhone = when {
                                    order.technicianPhone.isBlank() -> ""
                                    phoneEval.isAllowed -> " (${com.example.util.PersianDateUtil.toPersianDigits(order.technicianPhone)})"
                                    else -> ""
                                }
                                Text(
                                    text = "تکنسین اعزامی: ${order.technicianName}$displayPhone",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (order.technicianPhone.isNotBlank() && !phoneEval.isAllowed) {
                                    MaskedContactBadge(
                                        rawPhone = order.technicianPhone,
                                        evaluation = phoneEval,
                                        onUnlockClick = {
                                            governance.onRequestUnlock(phoneEval, "شماره تماس ${order.technicianName}")
                                        },
                                        testTag = "order_masked_tech_phone_${order.id}"
                                    )
                                }
                            }
                            if (order.scheduledDate.isNotBlank()) {
                                Text("زمان مراجعه: ${order.scheduledDate}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }

                if (order.estimatedCost > 0 || order.finalCost > 0) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (order.estimatedCost > 0) {
                                Text("برآورد هزینه: ${formatCurrency(order.estimatedCost)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            }
                            if (order.finalCost > 0) {
                                Text("هزینه نهایی فاکتور: ${formatCurrency(order.finalCost)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            if (order.partsSummary.isNotBlank()) {
                                Text("قطعات و اقدامات: ${order.partsSummary}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                if (order.managerNote.isNotBlank()) {
                    Text("توضیح مدیر: ${order.managerNote}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                run {
                    val governance = LocalDataGovernanceContext.current
                    val msgCount = governance.orderMessageCounts[order.id] ?: 0
                    val unreadCount = governance.unreadCountForOrder(order.id)
                    OutlinedButton(
                        onClick = { governance.onOpenOrderChat(order) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("resident_open_order_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ChatBubbleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (msgCount > 0) {
                                "گفتگوی داخل سفارش (${com.example.util.PersianDateUtil.formatInt(msgCount)})"
                            } else {
                                "گفتگوی داخل سفارش"
                            },
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        if (unreadCount > 0) {
                            Spacer(modifier = Modifier.width(8.dp))
                            UnreadChatBadge(
                                count = unreadCount,
                                modifier = Modifier.testTag("resident_order_unread_badge")
                            )
                        }
                    }
                }

                if (statusUpper == RepairOrderStatus.QUOTED) {
                    Button(
                        onClick = onApproveQuote,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("resident_approve_quote_button")
                    ) {
                        Text("تأیید هزینه و درخواست اعزام")
                    }
                }

                if (statusUpper in listOf(RepairOrderStatus.REQUESTED, RepairOrderStatus.QUOTED)) {
                    OutlinedButton(
                        onClick = { onCancelOrder("لغو توسط درخواست‌کننده") },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("resident_cancel_order_button")
                    ) {
                        Text("لغو سفارش تعمیر")
                    }
                }

                if (statusUpper in listOf(RepairOrderStatus.COMPLETED, RepairOrderStatus.PAID)) {
                    HorizontalDivider()
                    Text("ارزیابی کیفیت تعمیر (۱ تا ۵ ستاره):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (star in 1..5) {
                            IconButton(
                                onClick = { rating = star },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("repair_star_$star")
                            ) {
                                Icon(
                                    imageVector = if (star <= rating) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                    contentDescription = "امتیاز $star از ۵",
                                    tint = if (star <= rating) StatusWarning else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = feedbackText,
                        onValueChange = { feedbackText = it },
                        label = { Text("نظر شما درباره سرعت و کیفیت تعمیر") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onSubmitFeedback(rating, feedbackText) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("submit_repair_feedback_button")
                    ) {
                        Text("ثبت امتیاز و نظر")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("بستن")
            }
        }
    )
}
