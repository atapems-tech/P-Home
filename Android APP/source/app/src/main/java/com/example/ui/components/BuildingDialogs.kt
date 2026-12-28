package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.PaymentReceiptEntity
import com.example.ui.theme.OnStatusErrorContainer
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.util.AnnouncementCategoryOption
import com.example.util.AnnouncementNotificationHelper
import com.example.util.TicketingIntelligenceEngine

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewAnnouncementDialog(
    onDismiss: () -> Unit,
    onSubmit: (title: String, content: String, priority: String, displayRange: String, sendInstantNotification: Boolean) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf("IMPORTANT") }
    var selectedCategory by remember { mutableStateOf(AnnouncementCategoryOption.GENERAL_NEWS) }
    var customDisplayRange by remember { mutableStateOf("") }
    var sendInstantNotification by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("انتشار اطلاعیه و خبر ساختمان", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان اطلاعیه یا خبر *") },
                    placeholder = { Text("مثال: قطعی موقت آب جهت تعمیر پمپ") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("announcement_title_input")
                )

                Text(
                    text = "دسته‌بندی خبر:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AnnouncementCategoryOption.entries.chunked(2).forEach { rowCategories ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowCategories.forEach { category ->
                                FilterChip(
                                    selected = selectedCategory == category,
                                    onClick = { selectedCategory = category },
                                    label = { Text(category.persianLabel, maxLines = 1) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("announcement_category_${category.code}")
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "درجه اهمیت:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "NORMAL" to "عادی",
                        "IMPORTANT" to "مهم",
                        "CRITICAL" to "فوری"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = priority == key,
                            onClick = {
                                priority = key
                                sendInstantNotification = key == "IMPORTANT" || key == "CRITICAL"
                            },
                            label = { Text(label) },
                            modifier = Modifier.testTag("announcement_priority_$key")
                        )
                    }
                }

                OutlinedTextField(
                    value = customDisplayRange,
                    onValueChange = { customDisplayRange = it },
                    label = { Text("بازه زمانی یا توضیح کوتاه (اختیاری)") },
                    placeholder = { Text("مثال: امروز ساعت ۱۴ تا ۱۷") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("announcement_display_range_input")
                )

                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("متن اطلاعیه *") },
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("announcement_content_input")
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (sendInstantNotification) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { sendInstantNotification = !sendInstantNotification }
                        .testTag("announcement_instant_push_row")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = "اعلان فوری",
                            tint = if (sendInstantNotification) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ارسال اعلان فوری (نوتیفیکیشن) برای ساکنان",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "علاوه بر نمایش در صفحه اصلی ساکنان، نوتیفیکیشن فوری گوشی ارسال می‌شود.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = sendInstantNotification,
                            onCheckedChange = { sendInstantNotification = it },
                            modifier = Modifier.testTag("announcement_instant_push_switch")
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank() && content.isNotBlank()) {
                        val combinedDisplayRange = AnnouncementNotificationHelper.buildDisplayRange(
                            categoryLabel = selectedCategory.persianLabel,
                            customRange = customDisplayRange
                        )
                        onSubmit(
                            title.trim(),
                            content.trim(),
                            priority,
                            combinedDisplayRange,
                            sendInstantNotification
                        )
                    }
                },
                enabled = title.isNotBlank() && content.isNotBlank(),
                modifier = Modifier.testTag("btn_submit_announcement")
            ) {
                Text(if (sendInstantNotification) "انتشار و ارسال اعلان فوری" else "انتشار عمومی")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}

@Composable
fun ReviewPaymentDialog(
    payment: PaymentReceiptEntity,
    onDismiss: () -> Unit,
    onApprove: (managerNote: String) -> Unit,
    onReject: (reason: String) -> Unit
) {
    var showRejectReason by remember { mutableStateOf(false) }
    var managerNote by remember(payment.id) { mutableStateOf(payment.managerNote.orEmpty()) }
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = "بررسی رسید بانکی واحد ${payment.unitNumber}", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(text = "ساکن: ${payment.residentName}")
                Text(text = "مبلغ پرداختی: %,d تومان".format(payment.amount), fontWeight = FontWeight.Bold)
                Text(
                    text = "روش پرداخت: ${com.example.util.PaymentMethodOption.labelFor(payment.paymentMethod)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(text = "کد پیگیری بانکی: ${payment.trackingNumber}", color = MaterialTheme.colorScheme.primary)
                Text(text = "تاریخ واریز: ${payment.paymentDate}")
                if (payment.note.isNotBlank()) {
                    Text(text = "یادداشت ساکن: ${payment.note}", style = MaterialTheme.typography.bodySmall)
                }
                if (payment.receiptImageUrl.isNotBlank()) {
                    TicketAttachmentThumbnail(uriString = payment.receiptImageUrl)
                }

                if (!showRejectReason) {
                    OutlinedTextField(
                        value = managerNote,
                        onValueChange = { managerNote = it },
                        label = { Text("یادداشت مدیر (اختیاری)") },
                        placeholder = { Text("مثال: مطابقت با گردش حساب تأیید شد") },
                        modifier = Modifier.fillMaxWidth().testTag("review_payment_manager_note_input")
                    )
                } else {
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("دلیل عدم تأیید فیش") },
                        placeholder = { Text("مثال: عدم مشاهده گردش در حساب مدیر") },
                        modifier = Modifier.fillMaxWidth().testTag("reject_payment_reason_input")
                    )
                }
            }
        },
        confirmButton = {
            if (!showRejectReason) {
                Button(
                    onClick = { onApprove(managerNote.trim()) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StatusSuccessContainer,
                        contentColor = OnStatusSuccessContainer
                    ),
                    modifier = Modifier.testTag("approve_payment_button")
                ) {
                    Text("تأیید و کسر از بدهی", fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = { onReject(reason.trim().ifBlank { "عدم تطابق با تراکنش بانکی" }) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StatusErrorContainer,
                        contentColor = OnStatusErrorContainer
                    ),
                    modifier = Modifier.testTag("confirm_reject_payment_button")
                ) {
                    Text("ثبت رد نهایی", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            if (!showRejectReason) {
                OutlinedButton(
                    onClick = { showRejectReason = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError),
                    modifier = Modifier.testTag("start_reject_payment_button")
                ) {
                    Text("رد فیش")
                }
            } else {
                TextButton(onClick = { showRejectReason = false }) {
                    Text("بازگشت")
                }
            }
        }
    )
}

@Composable
fun ReviewTicketDialog(
    ticket: MaintenanceTicketEntity,
    onDismiss: () -> Unit,
    onSubmitResponse: (status: String, response: String) -> Unit
) {
    var response by remember { mutableStateOf(ticket.managerResponse) }
    var status by remember(ticket.id, ticket.status) {
        mutableStateOf(
            when (ticket.status.trim().uppercase()) {
                "REGISTERED", "SUBMITTED" -> "Submitted"
                "IN_PROGRESS", "INPROGRESS" -> "InProgress"
                "RESOLVED" -> "Resolved"
                "CLOSED" -> "Closed"
                else -> "Submitted"
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "پاسخ به گزارش خرابی واحد ${ticket.unitNumber}", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(text = "عنوان: ${ticket.title}", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SlaEvaluationBadge(sla = TicketingIntelligenceEngine.evaluateTicketSla(ticket))
                    TicketEndorsementBadge(
                        supporterCount = ticket.supporterCount,
                        supporterUnitsCsv = ticket.supporterUnitsCsv
                    )
                }
                Text(text = "شرح: ${ticket.description}", style = MaterialTheme.typography.bodyMedium)
                if (ticket.attachmentImageUrl.isNotBlank()) {
                    TicketAttachmentThumbnail(uriString = ticket.attachmentImageUrl)
                }
                Text(text = "اولویت: ${ticketPriorityLabel(ticket.priority)} | تاریخ: ${ticket.createdDate}", style = MaterialTheme.typography.bodySmall)

                Spacer(modifier = Modifier.height(4.dp))
                Text(text = "وضعیت پیگیری:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = (status == "Submitted"), onClick = { status = "Submitted" }, label = { Text("ثبت شده") })
                    FilterChip(selected = (status == "InProgress"), onClick = { status = "InProgress" }, label = { Text("در حال پیگیری") })
                    FilterChip(selected = (status == "Resolved"), onClick = { status = "Resolved" }, label = { Text("انجام شد") })
                }

                OutlinedTextField(
                    value = response,
                    onValueChange = { response = it },
                    label = { Text("پاسخ مدیر برای نمایش به ساکن") },
                    placeholder = { Text("مثال: با شرکت آسانسور هماهنگ شد.") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSubmitResponse(status, response) }) { Text("ثبت پاسخ") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}

@Composable
fun ServerStatusDialog(
    isManagerOnline: Boolean,
    lastSyncTimestamp: Long,
    onToggleOnline: () -> Unit,
    onManualSync: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (isManagerOnline) Icons.Default.CloudDone else Icons.Default.CloudOff,
                    contentDescription = null,
                    tint = if (isManagerOnline) StatusSuccess else StatusError
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("وضعیت شبکه و سرور مرجع (مدیر)", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isManagerOnline) StatusSuccessContainer.copy(alpha = 0.65f) else StatusErrorContainer.copy(alpha = 0.65f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = if (isManagerOnline) "وضعیت اتصال: آنلاین و متصل به فضای ابری" else "وضعیت اتصال: حالت آفلاین (حافظه محلی فعال)",
                            fontWeight = FontWeight.Bold,
                            color = if (isManagerOnline) OnStatusSuccessContainer else OnStatusErrorContainer
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "آخرین زمان همگام‌سازی: ${java.text.SimpleDateFormat("HH:mm:ss - yyyy/MM/dd", java.util.Locale.getDefault()).format(java.util.Date(lastSyncTimestamp))}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Text(text = "توضیح معماری همگام‌سازی:", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "• تمام اطلاعات ساختمان، واحدها، فیش‌ها و اطلاعیه‌ها به‌صورت Offline-First در پایگاه داده محلی (Room) ذخیره می‌شوند.\n• در صورت اتصال حساب گوگل، داده‌ها به‌صورت امن و مستقیم با Firebase Firestore همگام‌سازی می‌شوند.\n• در زمان قطعی اینترنت، عملیات روزمره بدون وقفه انجام شده و پس از اتصال مجدد به‌صورت خودکار به‌روز می‌گردند.",
                    style = MaterialTheme.typography.bodySmall,
                    lineHeight = 20.sp
                )

                Spacer(modifier = Modifier.height(4.dp))

                Button(onClick = onManualSync, modifier = Modifier.fillMaxWidth()) {
                    Icon(imageVector = Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("اجرای همگام‌سازی ابری و محلی")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("بستن") }
        }
    )
}
