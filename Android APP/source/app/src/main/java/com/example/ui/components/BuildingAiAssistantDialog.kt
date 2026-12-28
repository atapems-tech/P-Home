package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.RepairOrderScope
import com.example.data.model.RepairServiceCategory
import com.example.data.model.RepairUrgency
import com.example.ui.theme.OnStatusErrorContainer
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusWarningContainer
import com.example.ui.viewmodel.AiTriageUiState
import com.example.ui.viewmodel.AiUiState
import com.example.ui.viewmodel.BuildingAiViewModel
import com.example.ui.viewmodel.UserRole

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BuildingAiAssistantDialog(
    currentRole: UserRole,
    contextSummary: String,
    canCreateOrder: Boolean,
    onCreateRepairOrder: (scope: String, category: String, title: String, desc: String, urgency: String) -> Unit,
    onDismiss: () -> Unit,
    aiViewModel: BuildingAiViewModel = viewModel()
) {
    var mode by remember { mutableIntStateOf(0) }
    var promptText by remember { mutableStateOf("") }
    var issueInput by remember { mutableStateOf("") }

    val chatUiState by aiViewModel.chatUiState.collectAsStateWithLifecycle()
    val messages by aiViewModel.messages.collectAsStateWithLifecycle()
    val triageUiState by aiViewModel.triageUiState.collectAsStateWithLifecycle()

    val quickPrompts = remember(currentRole) {
        when (currentRole) {
            UserRole.MANAGER -> listOf(
                "خلاصه وضعیت مالی و بدهی‌های ساختمان را تحلیل کن",
                "یک اطلاعیه محترمانه برای شارژ ماهانه بنویس",
                "برنامه نگهداری پیشگیرانه ماه آینده را پیشنهاد بده"
            )
            UserRole.RESIDENT -> listOf(
                "کدام تخفیف فعال سرویس‌کاران برای واحد من به‌صرفه‌تر است؟",
                "نکات کاهش مصرف آب و برق مشاعات را بگو",
                "چطور گزارش خرابی دقیق‌تری ثبت کنم؟"
            )
            UserRole.TECHNICIAN -> listOf(
                "یک متن جذاب برای آگهی تخفیف سرویس دوره‌ای بنویس",
                "اولویت‌بندی سفارش‌های باز ساختمان را بررسی کن",
                "چک‌لیست ایمنی سرویس موتورخانه را بده"
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 600.dp)
                .heightIn(max = 680.dp)
                .testTag("building_ai_assistant_dialog")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "دستیار هوشمند ساختمان",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "دستیار هوشمند P-Home (Gemini)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "مشاور ساختمان، تحلیل تیکت‌ها و عیب‌یابی فوری",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (mode == 0 && messages.isNotEmpty()) {
                        IconButton(
                            onClick = { aiViewModel.clearChat() },
                            modifier = Modifier.size(48.dp).testTag("btn_clear_ai_chat")
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = "پاک کردن گفتگو")
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp).testTag("btn_close_ai_dialog")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "بستن دستیار هوشمند")
                    }
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = mode == 0,
                        onClick = { mode = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("ai_mode_chat")
                    ) {
                        Text("گفتگو و مشاوره")
                    }
                    SegmentedButton(
                        selected = mode == 1,
                        onClick = { mode = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("ai_mode_triage")
                    ) {
                        Text("عیب‌یابی هوشمند")
                    }
                }

                if (mode == 0) {
                    if (messages.isEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            quickPrompts.forEach { sample ->
                                FilterChip(
                                    selected = false,
                                    onClick = { aiViewModel.sendChatMessage(sample, contextSummary) },
                                    label = { Text(sample) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (msg.isUser) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = if (msg.isUser) "شما" else "دستیار هوشمند",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(text = msg.text, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }

                        if (chatUiState is AiUiState.Loading) {
                            item {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(8.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Text("در حال دریافت پاسخ هوشمند...", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        } else if (chatUiState is AiUiState.Streaming) {
                            item {
                                val streamingText = (chatUiState as AiUiState.Streaming).text
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = streamingText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        } else if (chatUiState is AiUiState.Error) {
                            item {
                                val err = (chatUiState as AiUiState.Error).message
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = StatusErrorContainer,
                                    modifier = Modifier.fillMaxWidth().testTag("ai_chat_error_banner")
                                ) {
                                    Text(
                                        text = err,
                                        color = OnStatusErrorContainer,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = promptText,
                            onValueChange = { promptText = it },
                            placeholder = { Text("سؤال خود درباره ساختمان را بنویسید...") },
                            maxLines = 3,
                            modifier = Modifier.weight(1f).testTag("ai_chat_input")
                        )
                        Button(
                            onClick = {
                                val query = promptText.trim()
                                if (query.isNotEmpty()) {
                                    promptText = ""
                                    aiViewModel.sendChatMessage(query, contextSummary)
                                }
                            },
                            enabled = promptText.isNotBlank() &&
                                chatUiState !is AiUiState.Loading &&
                                chatUiState !is AiUiState.Streaming,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("btn_send_ai_chat")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "ارسال پیام")
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = issueInput,
                            onValueChange = { issueInput = it },
                            label = { Text("شرح خرابی یا مشکل تأسیسات") },
                            placeholder = { Text("مثلاً: آسانسور بین طبقه ۲ و ۳ لرزش دارد یا آب گرم پکیج قطع شده...") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth().testTag("ai_triage_input")
                        )
                        Button(
                            onClick = { aiViewModel.analyzeIssueTriage(issueInput, contextSummary) },
                            enabled = issueInput.isNotBlank() && triageUiState !is AiTriageUiState.Loading,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_run_ai_triage")
                        ) {
                            if (triageUiState is AiTriageUiState.Loading) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("در حال تحلیل فنی...")
                            } else {
                                Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("تحلیل هوشمند و پیشنهاد تخصص")
                            }
                        }

                        when (val state = triageUiState) {
                            is AiTriageUiState.Error -> {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = StatusErrorContainer,
                                    modifier = Modifier.fillMaxWidth().testTag("ai_triage_error_banner")
                                ) {
                                    Text(
                                        text = state.message,
                                        color = OnStatusErrorContainer,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                            is AiTriageUiState.Success -> {
                                val res = state.result
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(res.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                        Text(
                                            text = "رشته پیشنهادی: ${RepairServiceCategory.persianLabel(res.serviceCategory)} • فوریت: ${RepairUrgency.persianLabel(res.urgency)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (res.summary.isNotBlank()) {
                                            Text(res.summary, style = MaterialTheme.typography.bodySmall)
                                        }
                                        if (res.diagnosisSteps.isNotEmpty()) {
                                            Text("اقدامات و بررسی‌های پیشنهادی:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                            res.diagnosisSteps.forEachIndexed { i, step ->
                                                Text("${i + 1}. $step", style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                        if (res.safetyNote.isNotBlank()) {
                                            Surface(shape = RoundedCornerShape(10.dp), color = StatusWarningContainer) {
                                                Text(
                                                    text = "نکته ایمنی: ${res.safetyNote}",
                                                    color = OnStatusWarningContainer,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier.padding(10.dp)
                                                )
                                            }
                                        }
                                        if (res.matchedOfferTip.isNotBlank()) {
                                            Text(
                                                text = "پیشنهاد تخفیف مرتبط: ${res.matchedOfferTip}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        if (canCreateOrder) {
                                            OutlinedButton(
                                                onClick = {
                                                    val scope = if (currentRole == UserRole.MANAGER) RepairOrderScope.COMMON_AREA else RepairOrderScope.PRIVATE_UNIT
                                                    onCreateRepairOrder(scope, res.serviceCategory, res.title, res.summary, res.urgency)
                                                    aiViewModel.resetTriage()
                                                    onDismiss()
                                                },
                                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_create_order_from_triage")
                                            ) {
                                                Text("تبدیل به سفارش تعمیر واقعی", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AiAssistantModalHost(
    state: AppModalDialogsState,
    onStateChange: (AppModalDialogsState) -> Unit,
    viewModel: com.example.ui.viewmodel.BuildingViewModel,
    currentRole: UserRole,
    building: com.example.data.model.BuildingEntity?,
    currentResidentUnit: com.example.data.model.UnitEntity?,
    units: List<com.example.data.model.UnitEntity>,
    tickets: List<com.example.data.model.MaintenanceTicketEntity>,
    repairOrders: List<com.example.data.model.RepairOrderEntity>
) {
    if (!state.showAiAssistantDialog) return
    val summaryState by viewModel.financialSummary.collectAsStateWithLifecycle()
    val offersState by viewModel.serviceOffers.collectAsStateWithLifecycle()
    val aiContext = remember(
        currentRole,
        building,
        currentResidentUnit,
        units,
        summaryState,
        tickets,
        repairOrders,
        offersState
    ) {
        BuildingAiViewModel.buildBuildingContextSummary(
            role = currentRole,
            building = building,
            currentUnit = currentResidentUnit,
            units = units,
            summary = summaryState,
            tickets = tickets,
            repairOrders = repairOrders,
            serviceOffers = offersState,
            formatCurrency = { viewModel.formatCurrency(it) }
        )
    }
    BuildingAiAssistantDialog(
        currentRole = currentRole,
        contextSummary = aiContext,
        canCreateOrder = currentRole != UserRole.TECHNICIAN,
        onCreateRepairOrder = { scope, cat, title, desc, urgency ->
            viewModel.createRepairOrder(
                targetUnitId = currentResidentUnit?.id,
                scope = scope,
                serviceCategory = cat,
                title = title,
                description = desc,
                preferredTimeSlot = "صبح (۹ تا ۱۳)",
                urgency = urgency
            )
        },
        onDismiss = { onStateChange(state.copy(showAiAssistantDialog = false)) }
    )
}
