package com.example.ui.components

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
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
import com.example.data.repository.AnnouncementTemplates
import com.example.data.repository.UnitDebtSplit
import com.example.util.AnnouncementCategoryOption
import com.example.util.AnnouncementNotificationHelper
import com.example.util.PersianDateUtil

data class AnnouncementDraftResult(
    val title: String,
    val content: String,
    val priority: String,
    val displayRange: String,
    val sendInstantNotification: Boolean,
    val categoryCode: String,
    val isPinned: Boolean,
    val expiresAtJalali: String,
    val eventDateJalali: String,
    val timeRangeSlot: String,
    val audienceType: String,
    val targetFloors: List<Int>,
    val attachmentImageUri: String,
    val externalLink: String
)

private val announcementTimeSlots = listOf(
    "تمام روز",
    "صبح (۸ تا ۱۲)",
    "ظهر (۱۲ تا ۱۶)",
    "عصر (۱۶ تا ۲۰)",
    "شب (۲۰ تا ۲۲)"
)

/**
 * فرم تمام‌عرض انتشار و ویرایش اطلاعیه با قالب آماده، مخاطب‌سازی هدفمند،
 * انتخابگر تاریخ/بازه شمسی، تاریخ انقضا، سنجاق‌کردن، تصویر پیوست و لینک.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnnouncementEditorDialog(
    editingAnnouncement: AnnouncementEntity? = null,
    editingExtras: AnnouncementExtras? = null,
    units: List<UnitEntity> = emptyList(),
    debtSplits: Map<String, UnitDebtSplit> = emptyMap(),
    onDismiss: () -> Unit,
    onSubmit: (AnnouncementDraftResult) -> Unit
) {
    val context = LocalContext.current
    val isEdit = editingAnnouncement != null

    var title by remember(editingAnnouncement?.id) { mutableStateOf(editingAnnouncement?.title.orEmpty()) }
    var content by remember(editingAnnouncement?.id) { mutableStateOf(editingAnnouncement?.content.orEmpty()) }
    var priority by remember(editingAnnouncement?.id) {
        mutableStateOf(
            when {
                editingAnnouncement?.priority.equals("CRITICAL", true) || editingAnnouncement?.priority.equals("URGENT", true) -> "CRITICAL"
                editingAnnouncement?.priority.equals("NORMAL", true) -> "NORMAL"
                else -> "IMPORTANT"
            }
        )
    }
    var selectedCategory by remember(editingAnnouncement?.id, editingExtras) {
        mutableStateOf(
            AnnouncementCategoryOption.entries.firstOrNull { it.code == editingExtras?.categoryCode }
                ?: AnnouncementCategoryOption.GENERAL_NEWS
        )
    }
    var isPinned by remember(editingAnnouncement?.id, editingExtras) { mutableStateOf(editingExtras?.isPinned ?: false) }
    var eventDateJalali by remember(editingAnnouncement?.id, editingExtras) { mutableStateOf(editingExtras?.eventDateJalali.orEmpty()) }
    var timeRangeSlot by remember(editingAnnouncement?.id, editingExtras) { mutableStateOf(editingExtras?.timeRangeSlot.orEmpty()) }
    var expiresAtJalali by remember(editingAnnouncement?.id, editingExtras) { mutableStateOf(editingExtras?.expiresAtJalali.orEmpty()) }
    var audience by remember(editingAnnouncement?.id, editingExtras) {
        mutableStateOf(editingExtras?.audienceEnum() ?: AnnouncementAudience.ALL)
    }
    var selectedFloors by remember(editingAnnouncement?.id, editingExtras) {
        mutableStateOf(editingExtras?.targetFloors?.toSet() ?: emptySet())
    }
    var attachmentUri by remember(editingAnnouncement?.id, editingExtras) {
        mutableStateOf(editingExtras?.attachmentImageUri.orEmpty())
    }
    var externalLink by remember(editingAnnouncement?.id, editingExtras) {
        mutableStateOf(editingExtras?.externalLink.orEmpty())
    }
    var sendInstantNotification by remember(editingAnnouncement?.id) {
        mutableStateOf(
            if (editingAnnouncement != null) AnnouncementNotificationHelper.isInstantPushEnabled(editingAnnouncement)
            else true
        )
    }

    val availableFloors = remember(units) {
        units.map { it.floorNumber }.distinct().sorted()
    }

    val previewMatchingCount = remember(units, debtSplits, audience, selectedFloors) {
        val tempExtras = AnnouncementExtras(
            announcementId = "preview",
            audienceType = audience.code,
            targetFloors = selectedFloors.toList()
        )
        units.count { tempExtras.matchesUnit(it, debtSplits) }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Throwable) {
            }
            attachmentUri = uri.toString().take(480)
        }
    }

    val canSubmit = title.isNotBlank() && content.isNotBlank() &&
        (audience != AnnouncementAudience.FLOORS || selectedFloors.isNotEmpty() || availableFloors.isEmpty())

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 560.dp)
                .heightIn(max = 760.dp)
                .testTag("announcement_editor_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(
                                text = if (isEdit) "ویرایش اطلاعیه ساختمان" else "انتشار اطلاعیه جدید",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "با قالب آماده، انتخاب مخاطب و تاریخ شمسی",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "بستن")
                    }
                }

                HorizontalDivider()

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Templates (only when creating or helpful shortcut)
                    if (!isEdit) {
                        Text(
                            text = "قالب‌های آماده (انتخاب با یک لمس):",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(AnnouncementTemplates.presets, key = { it.id }) { tpl ->
                                FilterChip(
                                    selected = title == tpl.title,
                                    onClick = {
                                        title = tpl.title
                                        selectedCategory = tpl.category
                                        priority = tpl.priority
                                        timeRangeSlot = tpl.timeRangeSlot
                                        content = tpl.content
                                        sendInstantNotification = tpl.priority != "NORMAL"
                                    },
                                    label = { Text(tpl.chipLabel, fontSize = 12.sp) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("announcement_template_${tpl.id}")
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("عنوان اطلاعیه یا خبر *") },
                        placeholder = { Text("مثال: قطعی موقت آب جهت تعمیر پمپ") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("announcement_title_input")
                    )

                    Text("دسته‌بندی:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AnnouncementCategoryOption.entries.forEach { category ->
                            FilterChip(
                                selected = selectedCategory == category,
                                onClick = { selectedCategory = category },
                                label = { Text(category.persianLabel, maxLines = 1, fontSize = 12.sp) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("announcement_category_${category.code}")
                            )
                        }
                    }

                    Text("درجه اهمیت:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("NORMAL" to "عادی", "IMPORTANT" to "مهم", "CRITICAL" to "فوری").forEach { (key, label) ->
                            FilterChip(
                                selected = priority == key,
                                onClick = {
                                    priority = key
                                    if (!isEdit) sendInstantNotification = key == "IMPORTANT" || key == "CRITICAL"
                                },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("announcement_priority_$key")
                            )
                        }
                    }

                    // Audience Targeting
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                    Icon(Icons.Default.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    Text("مخاطبان اطلاعیه:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                }
                                if (units.isNotEmpty()) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = "شامل ${PersianDateUtil.formatInt(previewMatchingCount)} واحد",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                                .testTag("announcement_audience_count")
                                        )
                                    }
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                AnnouncementAudience.entries.forEach { aud ->
                                    FilterChip(
                                        selected = audience == aud,
                                        onClick = { audience = aud },
                                        label = { Text(aud.persianLabel, fontSize = 11.sp) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("announcement_audience_${aud.code}")
                                    )
                                }
                            }
                            if (audience == AnnouncementAudience.FLOORS && availableFloors.isNotEmpty()) {
                                Text("طبقات مورد نظر را انتخاب کنید:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    availableFloors.forEach { floor ->
                                        val isPicked = floor in selectedFloors
                                        FilterChip(
                                            selected = isPicked,
                                            onClick = {
                                                selectedFloors = if (isPicked) selectedFloors - floor else selectedFloors + floor
                                            },
                                            label = { Text("طبقه ${PersianDateUtil.formatInt(floor)}", fontSize = 11.sp) },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("announcement_floor_$floor")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Selectable Shamsi Date & Time Slot (no free text!)
                    Text("زمان رویداد و بازه نمایش (اختیاری):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    PersianDatePickerField(
                        label = "تاریخ رویداد (شمسی)",
                        value = eventDateJalali,
                        onDateSelected = { eventDateJalali = it },
                        placeholder = "بدون تاریخ مشخص",
                        presets = ShamsiDatePresets.future,
                        clearable = true,
                        modifier = Modifier.testTag("announcement_event_date_input")
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(announcementTimeSlots, key = { it }) { slot ->
                            FilterChip(
                                selected = timeRangeSlot == slot,
                                onClick = { timeRangeSlot = if (timeRangeSlot == slot) "" else slot },
                                label = { Text(slot, fontSize = 11.sp) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("announcement_timeslot_$slot")
                            )
                        }
                    }

                    PersianDatePickerField(
                        label = "تاریخ انقضا و بایگانی خودکار (اختیاری)",
                        value = expiresAtJalali,
                        onDateSelected = { expiresAtJalali = it },
                        placeholder = "همیشه فعال بماند",
                        presets = ShamsiDatePresets.future,
                        clearable = true,
                        modifier = Modifier.testTag("announcement_expiry_date_input")
                    )

                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("متن اطلاعیه *") },
                        minLines = 3,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("announcement_content_input")
                    )

                    // Attachments (Image + External Link)
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_announcement_pick_image")
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (attachmentUri.isBlank()) "افزودن تصویر پیوست (اختیاری)" else "تغییر تصویر پیوست", fontSize = 12.sp)
                    }
                    if (attachmentUri.isNotBlank()) {
                        TicketAttachmentThumbnail(
                            uriString = attachmentUri,
                            onRemove = { attachmentUri = "" }
                        )
                    }

                    OutlinedTextField(
                        value = externalLink,
                        onValueChange = { externalLink = it.take(300) },
                        label = { Text("لینک مرجع یا صورت‌جلسه (اختیاری)") },
                        placeholder = { Text("https://...") },
                        leadingIcon = { Icon(Icons.Default.Link, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("announcement_link_input")
                    )

                    // Pin & Instant Push toggles
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isPinned) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { isPinned = !isPinned }
                            .testTag("announcement_pin_row")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.PushPin, contentDescription = null, tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("سنجاق کردن در بالای تابلو", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text("همیشه بالاتر از سایر اطلاعیه‌ها نمایش داده می‌شود.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = isPinned, onCheckedChange = { isPinned = it }, modifier = Modifier.testTag("announcement_pin_switch"))
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (sendInstantNotification) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { sendInstantNotification = !sendInstantNotification }
                            .testTag("announcement_instant_push_row")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = if (sendInstantNotification) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("ارسال اعلان فوری (نوتیفیکیشن)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text("نوتیفیکیشن فوری گوشی برای ساکنان صادر می‌شود.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = sendInstantNotification, onCheckedChange = { sendInstantNotification = it }, modifier = Modifier.testTag("announcement_instant_push_switch"))
                        }
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("انصراف")
                    }
                    Button(
                        onClick = {
                            if (canSubmit) {
                                val rangeSummary = listOfNotNull(
                                    eventDateJalali.takeIf { it.isNotBlank() }?.let { PersianDateUtil.toPersianDigits(it) },
                                    timeRangeSlot.takeIf { it.isNotBlank() }
                                ).joinToString(" • ")
                                val combinedRange = AnnouncementNotificationHelper.buildDisplayRange(
                                    categoryLabel = selectedCategory.persianLabel,
                                    customRange = rangeSummary
                                )
                                onSubmit(
                                    AnnouncementDraftResult(
                                        title = title.trim(),
                                        content = content.trim(),
                                        priority = priority,
                                        displayRange = combinedRange,
                                        sendInstantNotification = sendInstantNotification,
                                        categoryCode = selectedCategory.code,
                                        isPinned = isPinned,
                                        expiresAtJalali = expiresAtJalali.trim(),
                                        eventDateJalali = eventDateJalali.trim(),
                                        timeRangeSlot = timeRangeSlot.trim(),
                                        audienceType = audience.code,
                                        targetFloors = if (audience == AnnouncementAudience.FLOORS) selectedFloors.sorted() else emptyList(),
                                        attachmentImageUri = attachmentUri.trim(),
                                        externalLink = externalLink.trim()
                                    )
                                )
                            }
                        },
                        enabled = canSubmit,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_submit_announcement")
                    ) {
                        Text(
                            text = when {
                                isEdit -> "ذخیره تغییرات"
                                sendInstantNotification -> "انتشار و اعلان فوری"
                                else -> "انتشار اطلاعیه"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
