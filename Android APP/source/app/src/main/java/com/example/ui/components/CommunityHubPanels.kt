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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.UnitEntity
import com.example.data.repository.BuildingPoll
import com.example.data.repository.DirectMessageItem
import com.example.data.repository.DirectMessageThreadSummary
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarningContainer
import com.example.util.PersianDateUtil

/**
 * بخش نظرسنجی و رأی‌گیری آنلاین برای مصوبات ساختمان
 */
@Composable
fun PollsBoardPanel(
    polls: List<BuildingPoll>,
    isManager: Boolean,
    currentUnitId: String?,
    onCreatePollClick: () -> Unit,
    onVote: (pollId: String, optionId: String) -> Unit,
    onToggleClosed: (pollId: String, closed: Boolean) -> Unit,
    onDeletePoll: (pollId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("polls_board_panel"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isManager) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.HowToVote,
                        contentDescription = "نظرسنجی مصوبات",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "نظرسنجی و رأی‌گیری مصوبات",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "هر واحد یک رأی ثبت می‌کند و نتیجه به‌صورت لحظه‌ای نمایش داده می‌شود.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = onCreatePollClick,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_create_new_poll")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("نظرسنجی", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }

        if (polls.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.HowToVote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = if (isManager) {
                            "هنوز نظرسنجی فعالی ثبت نشده است. با دکمه «نظرسنجی» اولین رأی‌گیری ساختمان را بسازید."
                        } else {
                            "در حال حاضر نظرسنجی فعالی برای مصوبات ساختمان وجود ندارد."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            polls.forEach { poll ->
                val selectedOptionId = currentUnitId?.let { poll.selectedOptionForUnit(it) }
                val canVote = !poll.isClosed && !isManager && !currentUnitId.isNullOrBlank()

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("poll_card_${poll.id}")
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
                                text = poll.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (poll.isClosed) StatusWarningContainer else StatusSuccessContainer
                            ) {
                                Text(
                                    text = if (poll.isClosed) "پایان‌یافته" else "در حال رأی‌گیری",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (poll.isClosed) OnStatusWarningContainer else OnStatusSuccessContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        if (poll.description.isNotBlank()) {
                            Text(
                                text = poll.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Text(
                            text = buildString {
                                append("مجموع آرا: ${poll.totalVotes} واحد")
                                if (poll.deadlineDate.isNotBlank()) append(" • مهلت: ${poll.deadlineDate}")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )

                        poll.options.forEach { option ->
                            val isSelected = option.id == selectedOptionId
                            val count = poll.voteCountForOption(option.id)
                            val percent = poll.votePercentForOption(option.id)
                            val percentInt = (percent * 100f).toInt()

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                },
                                border = if (isSelected) {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                                } else {
                                    null
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = canVote) { onVote(poll.id, option.id) }
                                    .testTag("poll_option_${poll.id}_${option.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = "رأی شما",
                                                    tint = StatusSuccess,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            Text(
                                                text = option.text,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        }
                                        Text(
                                            text = "$percentInt% ($count)",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { percent },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                    )
                                }
                            }
                        }

                        if (!isManager && selectedOptionId != null) {
                            Text(
                                text = "رأی واحد شما ثبت شد (تا پایان مهلت قابل تغییر است).",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusSuccess
                            )
                        }

                        if (isManager) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { onToggleClosed(poll.id, !poll.isClosed) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("btn_toggle_poll_closed_${poll.id}")
                                ) {
                                    Icon(
                                        imageVector = if (poll.isClosed) Icons.Default.LockOpen else Icons.Default.Lock,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (poll.isClosed) "بازگشایی" else "بستن رأی‌گیری", fontSize = 12.sp)
                                }
                                IconButton(
                                    onClick = { onDeletePoll(poll.id) },
                                    modifier = Modifier.testTag("btn_delete_poll_${poll.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "حذف نظرسنجی",
                                        tint = StatusError.copy(alpha = 0.8f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * دیالوگ ایجاد نظرسنجی جدید توسط مدیر ساختمان
 */
@Composable
fun NewPollDialog(
    onDismiss: () -> Unit,
    onSubmit: (title: String, description: String, options: List<String>, deadlineDate: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var deadlineDate by remember { mutableStateOf(PersianDateUtil.todayJalali()) }
    val options = remember { mutableStateListOf("موافقم", "مخالفم") }

    val validOptions = options.map { it.trim() }.filter { it.isNotBlank() }.distinct()
    val canSubmit = title.isNotBlank() && validOptions.size >= 2

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "ایجاد نظرسنجی جدید مصوبات",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = { Text("عنوان نظرسنجی *") },
                    placeholder = { Text("مثال: رنگ‌آمیزی راهروها در بهار") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("poll_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(300) },
                    label = { Text("توضیحات مصوبه") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("poll_description_input")
                )
                PersianDatePickerField(
                    label = "مهلت رأی‌گیری (شمسی)",
                    value = deadlineDate,
                    onDateSelected = { deadlineDate = it },
                    presets = ShamsiDatePresets.future,
                    modifier = Modifier.testTag("poll_deadline_input")
                )

                Text(
                    text = "گزینه‌های رأی‌گیری (۲ تا ۵ گزینه):",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                options.forEachIndexed { idx, value ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        OutlinedTextField(
                            value = value,
                            onValueChange = { options[idx] = it.take(80) },
                            label = { Text("گزینه ${idx + 1}") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("poll_option_input_$idx")
                        )
                        if (options.size > 2) {
                            IconButton(
                                onClick = { options.removeAt(idx) }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "حذف گزینه ${idx + 1}"
                                )
                            }
                        }
                    }
                }

                if (options.size < 5) {
                    TextButton(
                        onClick = { options.add("") },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_add_poll_option")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("افزودن گزینه جدید")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(title.trim(), description.trim(), validOptions, deadlineDate.trim()) },
                enabled = canSubmit,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_submit_poll")
            ) {
                Text("انتشار نظرسنجی", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("انصراف")
            }
        }
    )
}

/**
 * پنل گفتگوی مستقیم بین مدیر ساختمان و ساکنان واحدها
 */
@Composable
fun DirectMessagesPanel(
    messages: List<DirectMessageItem>,
    threadSummaries: List<DirectMessageThreadSummary>,
    isManager: Boolean,
    units: List<UnitEntity>,
    currentUnit: UnitEntity?,
    onMarkThreadRead: (unitId: String) -> Unit,
    onSendMessage: (unitId: String, unitNumber: Int, residentName: String, body: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedUnitId by remember(isManager, currentUnit?.id) {
        mutableStateOf(if (!isManager) currentUnit?.id else null)
    }
    var draftText by remember { mutableStateOf("") }

    LaunchedEffect(selectedUnitId, messages.size) {
        if (!selectedUnitId.isNullOrBlank()) {
            onMarkThreadRead(selectedUnitId!!)
        }
    }

    val activeUnit = remember(selectedUnitId, units, currentUnit) {
        when {
            !isManager -> currentUnit
            selectedUnitId != null -> units.firstOrNull { it.id == selectedUnitId }
            else -> null
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("direct_messages_panel"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (isManager && selectedUnitId == null) {
            Text(
                text = "گفتگوی مستقیم با واحدها",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            if (units.isNotEmpty()) {
                Text(
                    text = "شروع پیام با واحد:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(units, key = { it.id }) { unit ->
                        FilterChip(
                            selected = false,
                            onClick = { selectedUnitId = unit.id },
                            label = { Text("واحد ${unit.unitNumber}") },
                            modifier = Modifier.testTag("dm_start_unit_${unit.unitNumber}")
                        )
                    }
                }
            }

            if (threadSummaries.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Forum,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "هنوز گفتگویی ثبت نشده است. یکی از واحدها را انتخاب کنید تا پیام ارسال شود.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                threadSummaries.forEach { summary ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedUnitId = summary.unitId }
                            .testTag("dm_thread_card_${summary.unitNumber}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "واحد ${summary.unitNumber} • ${summary.residentName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = summary.lastMessage.body,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (summary.unreadForManager > 0) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.primary
                                ) {
                                    Text(
                                        text = summary.unreadForManager.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val targetUnitId = activeUnit?.id ?: selectedUnitId.orEmpty()
            val targetUnitNumber = activeUnit?.unitNumber ?: threadSummaries.firstOrNull { it.unitId == targetUnitId }?.unitNumber ?: 0
            val targetResidentName = activeUnit?.residentName?.ifBlank { "واحد $targetUnitNumber" } ?: "واحد $targetUnitNumber"

            if (targetUnitId.isBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "برای گفتگوی مستقیم با مدیر، ابتدا واحد خود را متصل یا انتخاب کنید.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                val threadMessages = remember(messages, targetUnitId) {
                    messages.filter { it.unitId == targetUnitId }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isManager) {
                            IconButton(
                                onClick = { selectedUnitId = null },
                                modifier = Modifier.testTag("btn_dm_back_to_threads")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "بازگشت به فهرست گفتگوها"
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Default.Forum,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (isManager) {
                                "گفتگو با واحد $targetUnitNumber ($targetResidentName)"
                            } else {
                                "گفتگوی مستقیم با مدیر ساختمان (واحد $targetUnitNumber)"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (threadMessages.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "پیامی در این گفتگو ثبت نشده است. نخستین پیام خود را بنویسید.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        threadMessages.forEach { msg ->
                            val isOwn = if (isManager) msg.senderRole == "MANAGER" else msg.senderRole == "RESIDENT"
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (isOwn) Arrangement.End else Arrangement.Start
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isOwn) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    modifier = Modifier.fillMaxWidth(0.84f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = if (msg.senderRole == "MANAGER") "مدیر ساختمان" else "واحد ${msg.unitNumber}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = msg.body,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        if (msg.timestampLabel.isNotBlank()) {
                                            Text(
                                                text = msg.timestampLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                val quickReplies = if (isManager) {
                    listOf("دریافت شد، پیگیری می‌شود.", "لطفاً رسید واریز را ارسال کنید.")
                } else {
                    listOf("رسید شارژ ثبت شد.", "نیاز به هماهنگی تعمیر دارم.")
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(quickReplies) { quick ->
                        FilterChip(
                            selected = false,
                            onClick = { draftText = quick },
                            label = { Text(quick, fontSize = 11.sp) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = draftText,
                        onValueChange = { draftText = it.take(500) },
                        placeholder = { Text("پیام خود را بنویسید...") },
                        maxLines = 3,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("direct_message_input")
                    )
                    Button(
                        onClick = {
                            val clean = draftText.trim()
                            if (clean.isNotBlank()) {
                                onSendMessage(targetUnitId, targetUnitNumber, targetResidentName, clean)
                                draftText = ""
                            }
                        },
                        enabled = draftText.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_send_direct_message")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "ارسال پیام",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
