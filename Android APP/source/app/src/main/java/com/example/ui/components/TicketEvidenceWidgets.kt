package com.example.ui.components

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import com.example.util.SlaEvaluation
import com.example.util.SmartTicketSuggestion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun SlaEvaluationBadge(
    sla: SlaEvaluation,
    modifier: Modifier = Modifier
) {
    val bgColor = when {
        sla.isResolved -> StatusSuccessContainer
        sla.isBreached -> StatusErrorContainer
        sla.remainingHours <= 3 -> StatusWarningContainer
        else -> StatusInfoContainer
    }
    val fgColor = when {
        sla.isResolved -> OnStatusSuccessContainer
        sla.isBreached -> OnStatusErrorContainer
        sla.remainingHours <= 3 -> OnStatusWarningContainer
        else -> OnStatusInfoContainer
    }
    val iconColor = when {
        sla.isResolved -> StatusSuccess
        sla.isBreached -> StatusError
        sla.remainingHours <= 3 -> StatusWarning
        else -> StatusInfo
    }
    val icon = when {
        sla.isResolved -> Icons.Default.CheckCircle
        sla.isBreached -> Icons.Default.Warning
        else -> Icons.Default.Timer
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        modifier = modifier.testTag("sla_evaluation_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = sla.badgeLabel,
                tint = iconColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = sla.badgeLabel,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = fgColor
            )
        }
    }
}

@Composable
fun TicketEndorsementBadge(
    supporterCount: Int,
    supporterUnitsCsv: String,
    modifier: Modifier = Modifier
) {
    if (supporterCount <= 1) return
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = modifier.testTag("ticket_endorsement_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Group,
                contentDescription = "تأیید جمعی واحدها",
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(14.dp)
            )
            val unitsPreview = supporterUnitsCsv.split(",").filter { it.isNotBlank() }.take(4).joinToString("، ")
            Text(
                text = "هم‌رأیی $supporterCount واحد ($unitsPreview)",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@Composable
fun SmartTriageBanner(
    suggestion: SmartTicketSuggestion,
    currentCategory: String,
    currentPriority: String,
    onApplySuggestion: () -> Unit,
    modifier: Modifier = Modifier
) {
    val needsCategoryOrPriorityUpdate =
        !suggestion.suggestedCategory.equals(currentCategory, ignoreCase = true) ||
            !suggestion.suggestedPriority.equals(currentPriority, ignoreCase = true)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (!suggestion.safetyAlert.isNullOrBlank()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = StatusErrorContainer),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().testTag("smart_triage_safety_alert")
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "هشدار ایمنی",
                        tint = StatusError,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = suggestion.safetyAlert,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = OnStatusErrorContainer
                    )
                }
            }
        }

        if (needsCategoryOrPriorityUpdate) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth().testTag("smart_triage_suggestion_card")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "پیشنهاد هوشمند: ${ticketCategoryLabel(suggestion.suggestedCategory)} (${ticketPriorityLabel(suggestion.suggestedPriority)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    OutlinedButton(
                        onClick = onApplySuggestion,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("apply_smart_triage_button")
                    ) {
                        Text("اعمال", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun TicketAttachmentThumbnail(
    uriString: String,
    onRemove: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (uriString.isBlank()) return
    val context = LocalContext.current
    var showFullScreen by remember { mutableStateOf(false) }

    val loadedBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = uriString) {
        value = withContext(Dispatchers.IO) {
            try {
                val uri = Uri.parse(uriString)
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                    BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()
                }
            } catch (_: Throwable) {
                null
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier.fillMaxWidth().testTag("ticket_attachment_preview")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { if (loadedBitmap != null) showFullScreen = true }
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (loadedBitmap != null) {
                Image(
                    bitmap = loadedBitmap!!,
                    contentDescription = "تصویر پیوست خرابی",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.BrokenImage,
                            contentDescription = "تصویر پیوست ثبت شده",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(
                        imageVector = Icons.Default.PhotoCamera,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (loadedBitmap != null) "تصویر پیوست خرابی" else "شناسه تصویر پیوست‌ شده",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (loadedBitmap != null) "برای بزرگ‌نمایی لمس کنید" else "فایل تصویر روی دستگاه دیگری انتخاب شده است",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (loadedBitmap != null) {
                IconButton(
                    onClick = { showFullScreen = true },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Default.ZoomIn, contentDescription = "بزرگ‌نمایی تصویر خرابی")
                }
            }
            if (onRemove != null) {
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("remove_ticket_photo_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "حذف تصویر پیوست", tint = StatusError)
                }
            }
        }
    }

    if (showFullScreen && loadedBitmap != null) {
        Dialog(
            onDismissRequest = { showFullScreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.92f),
                modifier = Modifier.fillMaxSize().clickable { showFullScreen = false }
            ) {
                Box(modifier = Modifier.fillMaxSize().padding(20.dp)) {
                    Image(
                        bitmap = loadedBitmap!!,
                        contentDescription = "نمای کامل تصویر خرابی",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().align(Alignment.Center)
                    )
                    IconButton(
                        onClick = { showFullScreen = false },
                        modifier = Modifier.align(Alignment.TopEnd).minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "بستن تصویر",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
        }
    }
}

internal fun ticketCategoryLabel(category: String): String = when (category.uppercase()) {
    "ELEVATOR" -> "آسانسور"
    "LIGHTING" -> "روشنایی و برق"
    "PLUMBING", "FACILITIES" -> "تأسیسات و لوله‌کشی"
    "PARKING" -> "پارکینگ و جک"
    "CLEANING" -> "نظافت مشاعات"
    else -> "سایر موارد"
}

internal fun ticketPriorityLabel(priority: String): String = when (priority.uppercase()) {
    "EMERGENCY" -> "اضطراری (SLA ۳ ساعت)"
    "HIGH" -> "مهم (SLA ۱۲ ساعت)"
    else -> "عادی (SLA ۴۸ ساعت)"
}
