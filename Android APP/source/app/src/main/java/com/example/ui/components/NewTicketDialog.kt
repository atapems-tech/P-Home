package com.example.ui.components

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.MaintenanceTicketEntity
import com.example.util.TicketingIntelligenceEngine

@Composable
fun NewTicketDialog(
    existingOpenTickets: List<MaintenanceTicketEntity> = emptyList(),
    onEndorseExistingTicket: (MaintenanceTicketEntity) -> Unit = {},
    onDismiss: () -> Unit,
    onSubmit: (title: String, category: String, description: String, priority: String, attachmentUri: String) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("ELEVATOR") }
    var priority by remember { mutableStateOf("NORMAL") }
    var description by remember { mutableStateOf("") }
    var attachmentUri by remember { mutableStateOf("") }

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

    val triageSuggestion = remember(title, description) {
        if (title.trim().length + description.trim().length >= 4) {
            TicketingIntelligenceEngine.analyzeFaultText(title, description)
        } else {
            null
        }
    }
    val similarTickets = remember(title, description, category, existingOpenTickets) {
        if (title.trim().length >= 3) {
            TicketingIntelligenceEngine.findSimilarOpenTickets(
                title = title,
                description = description,
                category = category,
                existingTickets = existingOpenTickets
            )
        } else {
            emptyList()
        }
    }

    val categories = listOf(
        "ELEVATOR" to "آسانسور",
        "LIGHTING" to "روشنایی و برق",
        "PLUMBING" to "تأسیسات و لوله‌کشی",
        "PARKING" to "پارکینگ و درب ریموت",
        "CLEANING" to "نظافت مشاعات",
        "OTHER" to "سایر موارد"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = "ثبت گزارش خرابی یا پیشنهاد", fontWeight = FontWeight.Bold)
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
                    onValueChange = { title = it },
                    label = { Text("عنوان خرابی *") },
                    placeholder = { Text("مثال: لرزش کابین آسانسور در طبقه ۲") },
                    modifier = Modifier.fillMaxWidth().testTag("ticket_title_input")
                )

                triageSuggestion?.let { suggestion ->
                    SmartTriageBanner(
                        suggestion = suggestion,
                        currentCategory = category,
                        currentPriority = priority,
                        onApplySuggestion = {
                            category = suggestion.suggestedCategory
                            priority = suggestion.suggestedPriority
                        }
                    )
                }

                if (similarTickets.isNotEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("similar_open_tickets_card")
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "گزارش مشابهی در ساختمان ثبت شده است:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            similarTickets.take(2).forEach { sim ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${sim.title} (${sim.supporterCount} واحد)",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        onClick = { onEndorseExistingTicket(sim) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Default.ThumbUp, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(stringResource(R.string.ticket_endorse_action), fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                Text(text = "محل و نوع خرابی:", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.take(3).forEach { (catKey, catLabel) ->
                        FilterChip(
                            selected = (category == catKey),
                            onClick = { category = catKey },
                            label = { Text(catLabel, fontSize = 11.sp) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.drop(3).forEach { (catKey, catLabel) ->
                        FilterChip(
                            selected = (category == catKey),
                            onClick = { category = catKey },
                            label = { Text(catLabel, fontSize = 11.sp) }
                        )
                    }
                }

                Text(text = "اولویت و تعهد پاسخ (SLA):", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = (priority == "NORMAL"),
                        onClick = { priority = "NORMAL" },
                        label = { Text("عادی (۴۸س)") }
                    )
                    FilterChip(
                        selected = (priority == "HIGH"),
                        onClick = { priority = "HIGH" },
                        label = { Text("مهم (۱۲س)") }
                    )
                    FilterChip(
                        selected = (priority == "EMERGENCY"),
                        onClick = { priority = "EMERGENCY" },
                        label = { Text("اضطراری (۳س)") }
                    )
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("شرح کامل مشکل *") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("ticket_desc_input")
                )

                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("pick_ticket_photo_button")
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.add_ticket_photo_action), fontSize = 12.sp)
                }

                if (attachmentUri.isNotBlank()) {
                    TicketAttachmentThumbnail(
                        uriString = attachmentUri,
                        onRemove = { attachmentUri = "" }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank() && description.isNotBlank()) {
                        onSubmit(title, category, description, priority, attachmentUri)
                    }
                },
                enabled = title.isNotBlank() && description.isNotBlank(),
                modifier = Modifier.heightIn(min = 48.dp).testTag("submit_ticket_button")
            ) {
                Text("ثبت و ارسال به مدیر")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("انصراف")
            }
        }
    )
}
