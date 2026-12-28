package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AnnouncementEntity
import com.example.ui.screens.PriorityBadge
import com.example.ui.theme.OnStatusErrorContainer
import com.example.ui.theme.OnStatusInfoContainer
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import com.example.util.AnnouncementNotificationHelper
import com.example.util.PersianDateUtil

@Composable
fun AnnouncementInstantPushBadge(
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Default.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = "اعلان فوری",
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
fun ManagerImportantNewsQuickCard(
    announcements: List<AnnouncementEntity>,
    onPublishAnnouncementClick: () -> Unit,
    onOpenAnnouncementsBoard: () -> Unit,
    modifier: Modifier = Modifier
) {
    val urgentCount = remember(announcements) {
        announcements.count { AnnouncementNotificationHelper.isImportantOrUrgent(it) }
    }
    val latest = announcements.firstOrNull()

    val accent = if (urgentCount > 0) StatusWarning else MaterialTheme.colorScheme.primary

    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        tier = GlassTier.CARD,
        accentTint = accent,
        elevation = 5.dp,
        pressScale = 0.975f,
        onClick = onOpenAnnouncementsBoard,
        modifier = modifier
            .fillMaxWidth()
            .testTag("manager_announcements_quick_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            accent.copy(alpha = 0.08f),
                            Color.Transparent,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.04f)
                        )
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .glassInnerWell(
                                shape = RoundedCornerShape(12.dp),
                                accentTint = accent
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Campaign,
                            contentDescription = "اطلاعیه و اخبار ساختمان",
                            tint = accent,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "اطلاعیه‌ها و اخبار مهم ساختمان",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (announcements.isEmpty()) {
                                "هنوز اطلاعیه‌ای برای ساکنان منتشر نشده است"
                            } else {
                                "${PersianDateUtil.formatInt(announcements.size)} اطلاعیه فعال (${PersianDateUtil.formatInt(urgentCount)} مورد مهم یا فوری)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (latest != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassInnerWell(shape = RoundedCornerShape(14.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "آخرین خبر: ${latest.title}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            PriorityBadge(latest.priority)
                        }
                        if (latest.displayRange.isNotBlank()) {
                            Text(
                                text = PersianDateUtil.toPersianDigits(latest.displayRange),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = latest.content,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onPublishAnnouncementClick,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_manager_send_urgent_announcement")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "ارسال خبر / اعلان فوری",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onOpenAnnouncementsBoard,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(0.9f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_manager_open_announcements")
                ) {
                    Text(
                        text = "تابلو اعلانات",
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResidentImportantNewsBanner(
    announcements: List<AnnouncementEntity>,
    onViewAllAnnouncements: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var hasNotificationPermission by remember {
        mutableStateOf(AnnouncementNotificationHelper.hasNotificationPermission(context))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted || AnnouncementNotificationHelper.hasNotificationPermission(context)
    }

    val prioritizedAnnouncements = remember(announcements) {
        announcements.sortedWith(
            compareByDescending<AnnouncementEntity> {
                it.priority.equals("CRITICAL", true) || it.priority.equals("URGENT", true)
            }.thenByDescending {
                it.priority.equals("IMPORTANT", true) || AnnouncementNotificationHelper.isInstantPushEnabled(it)
            }.thenByDescending { it.createdTimestamp }
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("resident_notification_permission_banner")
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
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "دریافت اعلان فوری اخبار ساختمان",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "برای دریافت نوتیفیکیشن فوری اطلاعیه‌های مهم مدیر، مجوز اعلان را فعال کنید.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_resident_enable_notifications")
                    ) {
                        Text("فعال‌سازی")
                    }
                }
            }
        }

        if (prioritizedAnnouncements.isNotEmpty()) {
            val topItem = prioritizedAnnouncements.first()
            val hasUrgent = prioritizedAnnouncements.any {
                it.priority.equals("CRITICAL", true) || it.priority.equals("URGENT", true)
            }
            val hasImportant = prioritizedAnnouncements.any {
                it.priority.equals("IMPORTANT", true) || AnnouncementNotificationHelper.isInstantPushEnabled(it)
            }

            val containerColor = when {
                hasUrgent -> StatusErrorContainer
                hasImportant -> StatusWarningContainer
                else -> StatusInfoContainer
            }
            val onContainerColor = when {
                hasUrgent -> OnStatusErrorContainer
                hasImportant -> OnStatusWarningContainer
                else -> OnStatusInfoContainer
            }
            val borderColor = when {
                hasUrgent -> StatusError
                hasImportant -> StatusWarning
                else -> StatusInfo
            }

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = containerColor),
                border = BorderStroke(1.25.dp, borderColor),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("resident_important_news_banner")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (hasUrgent) Icons.Default.NotificationsActive else Icons.Default.Campaign,
                                contentDescription = "اخبار مهم ساختمان",
                                tint = borderColor,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    text = "اخبار و اطلاعیه‌های مهم ساختمان",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = onContainerColor
                                )
                                Text(
                                    text = if (hasUrgent) {
                                        "اطلاعیه فوری از طرف مدیر ساختمان ثبت شده است"
                                    } else {
                                        "${PersianDateUtil.formatInt(prioritizedAnnouncements.size)} اطلاعیه فعال در تابلو ساختمان"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = onContainerColor.copy(alpha = 0.85f)
                                )
                            }
                        }

                        TextButton(
                            onClick = onViewAllAnnouncements,
                            colors = ButtonDefaults.textButtonColors(contentColor = onContainerColor),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_resident_view_all_announcements")
                        ) {
                            Text("مشاهده همه (${PersianDateUtil.formatInt(prioritizedAnnouncements.size)})", fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    prioritizedAnnouncements.take(2).forEachIndexed { index, item ->
                        if (index > 0) {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 8.dp),
                                color = borderColor.copy(alpha = 0.25f)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("resident_news_item_${item.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    PriorityBadge(item.priority)
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (AnnouncementNotificationHelper.isInstantPushEnabled(item)) {
                                        AnnouncementInstantPushBadge()
                                    }
                                    if (item.displayRange.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Text(
                                                text = item.displayRange,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    if (item.publishDate.isNotBlank()) {
                                        Text(
                                            text = "انتشار: ${item.publishDate}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.align(Alignment.CenterVertically)
                                        )
                                    }
                                }

                                Text(
                                    text = item.content,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = if (topItem.id == item.id) 4 else 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
