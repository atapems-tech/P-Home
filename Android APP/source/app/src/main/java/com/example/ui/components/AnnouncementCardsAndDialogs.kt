package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AnnouncementEntity
import com.example.data.model.UnitEntity
import com.example.data.repository.AnnouncementAudience
import com.example.data.repository.AnnouncementExtras
import com.example.data.repository.UnitDebtSplit
import com.example.ui.screens.PriorityBadge
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.util.AnnouncementCategoryOption
import com.example.util.AnnouncementNotificationHelper
import com.example.util.PersianDateUtil

/**
 * کارت مدرن اطلاعیه با نوار رنگی اولویت، نشانگر سنجاق/مخاطب/انقضا،
 * تصویر پیوست، لینک مرجع، آمار بازدید واحدها (مدیر) و دکمه «دیدم» (ساکن).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModernAnnouncementCard(
    announcement: AnnouncementEntity,
    extras: AnnouncementExtras?,
    isReadOnly: Boolean,
    isExpired: Boolean,
    matchingUnits: List<UnitEntity>,
    currentUnitId: String?,
    onEditClick: () -> Unit,
    onTogglePinClick: () -> Unit,
    onResendNotificationClick: () -> Unit,
    onShareClick: () -> Unit,
    onDeleteRequest: () -> Unit,
    onOpenReadStatsClick: () -> Unit,
    onMarkAsReadClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val hasInstantPush = AnnouncementNotificationHelper.isInstantPushEnabled(announcement)
    val isPinned = extras?.isPinned == true
    val accentColor = when {
        isExpired -> MaterialTheme.colorScheme.outline
        announcement.priority.equals("CRITICAL", true) || announcement.priority.equals("URGENT", true) -> StatusError
        announcement.priority.equals("IMPORTANT", true) -> StatusWarning
        else -> StatusInfo
    }
    val categoryLabel = remember(extras?.categoryCode) {
        AnnouncementCategoryOption.entries.firstOrNull { it.code == extras?.categoryCode }?.persianLabel
    }
    val totalAudience = matchingUnits.size
    val readCount = remember(matchingUnits, extras?.readByUnitIds) {
        if (extras == null) 0
        else matchingUnits.count { extras.hasRead(it.id) }
    }
    val readRatio = if (totalAudience > 0) (readCount.toFloat() / totalAudience.toFloat()).coerceIn(0f, 1f) else 0f
    val hasCurrentUnitRead = !currentUnitId.isNullOrBlank() && (extras?.hasRead(currentUnitId) == true)

    LiquidGlassCard(
        shape = RoundedCornerShape(20.dp),
        tier = if (isExpired) GlassTier.SUBTLE else GlassTier.CARD,
        accentTint = if (isPinned && !isExpired) MaterialTheme.colorScheme.primary else null,
        elevation = if (isPinned && !isExpired) 6.dp else 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("announcement_card_${announcement.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            // RTL Start Accent Strip
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(accentColor.copy(alpha = 0.85f))
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header Row: Title + Priority Badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isPinned) {
                            Icon(
                                imageVector = Icons.Default.PushPin,
                                contentDescription = "سنجاق‌شده",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(16.dp)
                                    .testTag("announcement_pinned_icon_${announcement.id}")
                            )
                        }
                        Text(
                            text = announcement.title,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                    PriorityBadge(announcement.priority)
                }

                // Meta Chips Row
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isExpired) {
                        MetaPill(
                            text = "بایگانی‌شده",
                            container = MaterialTheme.colorScheme.surfaceVariant,
                            content = MaterialTheme.colorScheme.onSurfaceVariant,
                            icon = { Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(12.dp)) }
                        )
                    }
                    if (hasInstantPush && !isExpired) {
                        AnnouncementInstantPushBadge(
                            modifier = Modifier.testTag("announcement_instant_badge_${announcement.id}")
                        )
                    }
                    if (!categoryLabel.isNullOrBlank()) {
                        MetaPill(
                            text = categoryLabel,
                            container = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            content = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    if (extras != null && extras.audienceEnum() != AnnouncementAudience.ALL) {
                        MetaPill(
                            text = extras.audienceBadgeLabel(),
                            container = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.8f),
                            content = MaterialTheme.colorScheme.onTertiaryContainer,
                            icon = { Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(12.dp)) }
                        )
                    }
                }

                // Date & Display Range Line
                val rangeText = PersianDateUtil.toPersianDigits(announcement.displayRange)
                val publishText = PersianDateUtil.toPersianDigits(announcement.publishDate)
                val expiryText = extras?.expiresAtJalali?.takeIf { it.isNotBlank() }?.let { PersianDateUtil.toPersianDigits(it) }
                Text(
                    text = buildString {
                        append("انتشار: $publishText")
                        if (rangeText.isNotBlank()) append(" • $rangeText")
                        if (expiryText != null) append(" • انقضا: $expiryText")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Body Content
                Text(
                    text = announcement.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f)
                )

                // Optional Attachment Image
                if (!extras?.attachmentImageUri.isNullOrBlank()) {
                    TicketAttachmentThumbnail(
                        uriString = extras?.attachmentImageUri.orEmpty(),
                        onRemove = null
                    )
                }

                // Optional External Link (safe http/https check)
                val rawLink = extras?.externalLink.orEmpty().trim()
                if (rawLink.startsWith("https://", true) || rawLink.startsWith("http://", true)) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(rawLink)))
                                }
                            }
                            .heightIn(min = 48.dp)
                            .testTag("btn_announcement_open_link_${announcement.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Text(
                                text = "مشاهده لینک مرجع",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Manager Read Receipt Stats Bar
                if (!isReadOnly && totalAudience > 0) {
                    val percent = (readRatio * 100).toInt()
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onOpenReadStatsClick() }
                            .heightIn(min = 48.dp)
                            .testTag("btn_announcement_read_stats_${announcement.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.Visibility, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                                    Text(
                                        text = "${PersianDateUtil.formatInt(readCount)} از ${PersianDateUtil.formatInt(totalAudience)} واحد دیده‌اند",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "${PersianDateUtil.formatInt(percent)}٪",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            LinearProgressIndicator(
                                progress = { readRatio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(99.dp)),
                                color = if (percent >= 80) StatusSuccess else MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                // Actions Row
                if (isReadOnly) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onShareClick,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_share_announcement_${announcement.id}")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("اشتراک", fontSize = 12.sp)
                        }
                        if (!currentUnitId.isNullOrBlank()) {
                            if (hasCurrentUnitRead) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = StatusSuccessContainer,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("badge_announcement_read_${announcement.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = "خوانده شد",
                                            color = OnStatusSuccessContainer,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            } else {
                                FilledTonalButton(
                                    onClick = onMarkAsReadClick,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("btn_mark_announcement_read_${announcement.id}")
                                ) {
                                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("دیدم", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onEditClick,
                                modifier = Modifier.testTag("btn_edit_announcement_${announcement.id}")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "ویرایش اطلاعیه", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            }
                            IconButton(
                                onClick = onTogglePinClick,
                                modifier = Modifier.testTag("btn_pin_announcement_${announcement.id}")
                            ) {
                                Icon(
                                    imageVector = if (isPinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                                    contentDescription = if (isPinned) "برداشتن سنجاق" else "سنجاق کردن",
                                    tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = onResendNotificationClick,
                                modifier = Modifier.testTag("btn_resend_announcement_notif_${announcement.id}")
                            ) {
                                Icon(Icons.Default.NotificationsActive, contentDescription = "بازارسال اعلان فوری", tint = StatusWarning, modifier = Modifier.size(20.dp))
                            }
                            IconButton(
                                onClick = onShareClick,
                                modifier = Modifier.testTag("btn_share_announcement_${announcement.id}")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "اشتراک‌گذاری", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                            }
                        }
                        IconButton(
                            onClick = onDeleteRequest,
                            modifier = Modifier.testTag("btn_delete_announcement_${announcement.id}")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "حذف اطلاعیه", tint = StatusError.copy(alpha = 0.85f), modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetaPill(
    text: String,
    container: Color,
    content: Color,
    icon: (@Composable () -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = container
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Box { icon() }
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = content,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

/**
 * پنجره تأیید حذف دو مرحله‌ای اطلاعیه.
 */
@Composable
fun AnnouncementDeleteConfirmDialog(
    announcement: AnnouncementEntity,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("announcement_delete_confirm_dialog"),
        title = { Text("حذف اطلاعیه", fontWeight = FontWeight.Bold) },
        text = {
            Text(
                text = "آیا از حذف اطلاعیه «${announcement.title}» مطمئن هستید؟ این عمل قابل بازگشت نیست.",
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_confirm_delete_announcement")
            ) {
                Text("بله، حذف شود")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("انصراف")
            }
        }
    )
}

/**
 * دیالوگ آمار دقیق بازدید واحدها برای هر اطلاعیه (دیده‌شده / ندیده‌شده).
 */
@Composable
fun AnnouncementReadStatsDialog(
    announcement: AnnouncementEntity,
    extras: AnnouncementExtras?,
    matchingUnits: List<UnitEntity>,
    debtSplits: Map<String, UnitDebtSplit>,
    onDismiss: () -> Unit
) {
    val readUnits = remember(matchingUnits, extras) {
        matchingUnits.filter { extras?.hasRead(it.id) == true }.sortedBy { it.unitNumber }
    }
    val unreadUnits = remember(matchingUnits, extras) {
        matchingUnits.filter { extras?.hasRead(it.id) != true }.sortedBy { it.unitNumber }
    }
    val percent = if (matchingUnits.isNotEmpty()) (readUnits.size * 100) / matchingUnits.size else 0

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 460.dp)
                .heightIn(max = 620.dp)
                .testTag("announcement_read_stats_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.DoneAll, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("آمار بازدید اطلاعیه", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(announcement.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                HorizontalDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "${PersianDateUtil.formatInt(readUnits.size)} از ${PersianDateUtil.formatInt(matchingUnits.size)} واحد دیده‌اند (${PersianDateUtil.formatInt(percent)}٪)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            LinearProgressIndicator(
                                progress = { percent / 100f },
                                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(99.dp))
                            )
                        }
                    }

                    Text(
                        text = "واحدهای دیده‌شده (${PersianDateUtil.formatInt(readUnits.size)})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = StatusSuccess
                    )
                    if (readUnits.isEmpty()) {
                        Text("هنوز هیچ واحدی دکمه «دیدم» را نزده است.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        readUnits.forEach { unit ->
                            val owner = debtSplits[unit.id]?.ownerName?.takeIf { it.isNotBlank() }
                            Text(
                                text = "• واحد ${PersianDateUtil.formatInt(unit.unitNumber)} — ${unit.residentName.ifBlank { owner ?: "ساکن" }}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    HorizontalDivider()

                    Text(
                        text = "واحدهای ندیده‌شده (${PersianDateUtil.formatInt(unreadUnits.size)})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = StatusWarning
                    )
                    if (unreadUnits.isEmpty()) {
                        Text("همه واحدهای مشمول این اطلاعیه را مطالعه کرده‌اند.", style = MaterialTheme.typography.bodySmall, color = StatusSuccess)
                    } else {
                        unreadUnits.forEach { unit ->
                            val owner = debtSplits[unit.id]?.ownerName?.takeIf { it.isNotBlank() }
                            Text(
                                text = "• واحد ${PersianDateUtil.formatInt(unit.unitNumber)} — ${unit.residentName.ifBlank { owner ?: "ساکن" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                HorizontalDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("بستن")
                    }
                }
            }
        }
    }
}
