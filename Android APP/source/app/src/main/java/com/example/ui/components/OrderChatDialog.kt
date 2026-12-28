package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.RepairOrderEntity
import com.example.data.repository.OrderChatMessage
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import com.example.ui.viewmodel.UserRole
import com.example.util.PersianDateUtil
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * دیالوگ گفتگوی متنی کنترل‌شده داخل سفارش تعمیر (ساکن، تکنسین و مدیر)
 * همراه با پنهان‌سازی خودکار شماره تماس برای حفظ حریم خصوصی
 */
@Composable
fun OrderChatDialog(
    order: RepairOrderEntity,
    currentRole: UserRole,
    currentUserName: String,
    messages: List<OrderChatMessage>,
    onSendMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember(order.id) { mutableStateOf("") }
    var lastRedactionNotice by remember(order.id) { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val currentRoleKey = currentRole.name.uppercase()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
            lastRedactionNotice = messages.last().containsRedactedPhone
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LiquidGlassCard(
            shape = RoundedCornerShape(24.dp),
            tier = GlassTier.DENSE,
            accentTint = MaterialTheme.colorScheme.primary,
            elevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 520.dp)
                .heightIn(min = 380.dp, max = 640.dp)
                .testTag("order_chat_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .glassInnerWell(
                                shape = RoundedCornerShape(13.dp),
                                accentTint = MaterialTheme.colorScheme.primary
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.ChatBubbleOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "گفتگوی داخل سفارش ${PersianDateUtil.toPersianDigits(order.orderCode)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${order.title} • واحد ${PersianDateUtil.formatInt(order.unitNumber)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("order_chat_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "بستن گفتگو"
                        )
                    }
                }

                // Privacy guard banner
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (lastRedactionNotice) StatusWarningContainer
                    else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(
                        0.8.dp,
                        if (lastRedactionNotice) StatusWarning.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = if (lastRedactionNotice) OnStatusWarningContainer else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (lastRedactionNotice) {
                                "برای حفظ حریم خصوصی، شماره تماس ارسال‌شده به‌صورت خودکار پنهان شد."
                            } else {
                                "هماهنگی امن با نظارت مدیر؛ شماره‌های تماس در پیام‌ها خودکار مخفی می‌شوند."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (lastRedactionNotice) OnStatusWarningContainer else MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Messages list
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 180.dp, max = 360.dp)
                        .glassInnerWell(shape = RoundedCornerShape(16.dp))
                ) {
                    if (messages.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 42.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ChatBubbleOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = "هنوز پیامی ثبت نشده است",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "زمان حضور، جزئیات خرابی یا هزینه را همین‌جا هماهنگ کنید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("order_chat_message_list")
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                val isMine = msg.senderRole.equals(currentRoleKey, ignoreCase = true)
                                OrderChatBubble(
                                    message = msg,
                                    isMine = isMine
                                )
                            }
                        }
                    }
                }

                // Role-specific quick replies
                val quickReplies = remember(currentRoleKey) {
                    quickRepliesForRole(currentRoleKey)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickReplies.forEachIndexed { idx, preset ->
                        FilterChip(
                            selected = draft == preset,
                            onClick = { draft = preset },
                            label = {
                                Text(
                                    text = preset,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("order_chat_quick_reply_$idx")
                        )
                    }
                }

                // Composer
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { if (it.length <= 600) draft = it },
                        placeholder = {
                            Text(
                                text = "پیام برای هماهنگی سفارش...",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        maxLines = 3,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("order_chat_input")
                    )
                    val sendInteraction = remember { MutableInteractionSource() }
                    val canSend = draft.trim().isNotEmpty()
                    Surface(
                        shape = CircleShape,
                        color = if (canSend) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .size(48.dp)
                            .pressScaleFeedback(sendInteraction)
                            .testTag("order_chat_send_button"),
                        onClick = {
                            val content = draft.trim()
                            if (content.isNotEmpty()) {
                                onSendMessage(content)
                                draft = ""
                            }
                        },
                        enabled = canSend,
                        interactionSource = sendInteraction
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "ارسال پیام",
                                tint = if (canSend) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "ارسال با عنوان: ${currentUserName.ifBlank { roleLabelPersian(currentRoleKey) }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun OrderChatBubble(
    message: OrderChatMessage,
    isMine: Boolean
) {
    val roleLabel = roleLabelPersian(message.senderRole)
    val badgeColor = when (message.senderRole.uppercase()) {
        "MANAGER" -> MaterialTheme.colorScheme.tertiary
        "TECHNICIAN" -> StatusSuccess
        else -> MaterialTheme.colorScheme.primary
    }
    val bubbleColor = if (isMine) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val borderColor = if (isMine) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 14.dp,
                topEnd = 14.dp,
                bottomStart = if (isMine) 14.dp else 4.dp,
                bottomEnd = if (isMine) 4.dp else 14.dp
            ),
            color = bubbleColor,
            border = BorderStroke(0.8.dp, borderColor),
            modifier = Modifier.widthIn(max = 290.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = roleLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor,
                        maxLines = 1
                    )
                    if (message.senderName.isNotBlank()) {
                        Text(
                            text = "• ${message.senderName}",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = message.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (message.containsRedactedPhone) {
                        Text(
                            text = "شماره پنهان شد",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            color = StatusWarning,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }
                    Text(
                        text = formatChatTimePersian(message.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun roleLabelPersian(role: String): String = when (role.uppercase()) {
    "MANAGER" -> "مدیر"
    "TECHNICIAN" -> "تکنسین"
    else -> "ساکن"
}

private fun formatChatTimePersian(timestamp: Long): String {
    if (timestamp <= 0L) return ""
    val fmt = SimpleDateFormat("HH:mm", Locale.US)
    return PersianDateUtil.toPersianDigits(fmt.format(Date(timestamp)))
}

/**
 * نشانگر تعداد پیام‌های خوانده‌نشده گفتگوی داخل سفارش تعمیر
 */
@Composable
fun UnreadChatBadge(
    count: Int,
    modifier: Modifier = Modifier
) {
    if (count <= 0) return
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
    ) {
        Text(
            text = "${PersianDateUtil.formatInt(count)} جدید",
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimary,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

/**
 * پاسخ‌های آماده سریع متناسب با نقش کاربر در گفتگوی داخل سفارش
 */
fun quickRepliesForRole(role: String): List<String> = when (role.trim().uppercase()) {
    "MANAGER" -> listOf(
        "پیام شما بررسی شد",
        "هماهنگی با تکنسین انجام شد",
        "لطفاً زمان حضور را اعلام کنید",
        "تکمیل و تسویه تأیید شد"
    )
    "TECHNICIAN" -> listOf(
        "هم‌اکنون در مسیر هستم",
        "زمان مراجعه را تأیید می‌کنم",
        "نیاز به بررسی و قطعه در محل",
        "کار تعمیر انجام شد"
    )
    else -> listOf(
        "امروز عصر منزل هستم",
        "زمان حضور را تأیید می‌کنم",
        "لطفاً برآورد هزینه را اعلام کنید",
        "تشکر، مشکل برطرف شد"
    )
}

