package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderScope
import com.example.data.model.RepairServiceCategory
import com.example.data.model.RepairUrgency
import com.example.data.model.TechnicianEntity
import com.example.data.model.UnitEntity
import com.example.ui.viewmodel.UserRole
import com.example.util.PersianDateUtil
import com.example.util.ServiceSuperappCatalog

private val REPAIR_TIME_SLOT_OPTIONS = listOf(
    "صبح (۹ تا ۱۳)",
    "عصر (۱۴ تا ۱۸)",
    "اورژانسی / فوری"
)

private val RECURRING_INTERVAL_OPTIONS = listOf(
    7 to "هر هفته",
    14 to "هر ۲ هفته",
    30 to "ماهانه",
    90 to "فصلی"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateRepairOrderDialog(
    units: List<UnitEntity>,
    currentRole: UserRole,
    currentResidentUnit: UnitEntity?,
    sourceTicket: MaintenanceTicketEntity? = null,
    availableTechnicians: List<TechnicianEntity> = emptyList(),
    initialCategory: String? = null,
    initialSubServiceIds: List<String> = emptyList(),
    initialHandymanMode: Boolean = false,
    initialOrderToRepeat: RepairOrderEntity? = null,
    formatCurrency: (Long) -> String = { "${PersianDateUtil.formatInt(it.toInt())} تومان" },
    onCreateRecurringSchedule: ((title: String, category: String, intervalDays: Int, estimatedBudget: Long, notes: String) -> Unit)? = null,
    onDismiss: () -> Unit,
    onSubmitWithEstimate: ((
        targetUnitId: String?,
        scope: String,
        serviceCategory: String,
        title: String,
        description: String,
        preferredTimeSlot: String,
        urgency: String,
        estimatedCost: Long
    ) -> Unit)? = null,
    onSubmit: (
        targetUnitId: String?,
        scope: String,
        serviceCategory: String,
        title: String,
        description: String,
        preferredTimeSlot: String,
        urgency: String
    ) -> Unit
) {
    var currentStep by remember { mutableIntStateOf(0) } // 0 = خدمت، 1 = زمان/قیمت/بیمه، 2 = تطبیق هوشمند و تأیید
    var handymanMode by remember(initialHandymanMode) { mutableStateOf(initialHandymanMode) }
    var categorySearch by remember { mutableStateOf("") }

    var scope by remember(sourceTicket, initialOrderToRepeat, initialCategory) {
        mutableStateOf(
            when {
                initialOrderToRepeat != null -> initialOrderToRepeat.scope
                sourceTicket != null && sourceTicket.category.uppercase() in listOf("ELEVATOR", "LIGHTING", "PARKING", "CLEANING") ->
                    RepairOrderScope.COMMON_AREA
                initialCategory != null -> ServiceSuperappCatalog.categoryMeta(initialCategory).defaultScope
                currentRole == UserRole.MANAGER -> RepairOrderScope.COMMON_AREA
                else -> RepairOrderScope.PRIVATE_UNIT
            }
        )
    }
    var serviceCategory by remember(sourceTicket, initialOrderToRepeat, initialCategory) {
        mutableStateOf(
            initialOrderToRepeat?.serviceCategory
                ?: initialCategory
                ?: sourceTicket?.let { RepairServiceCategory.fromTicketCategory(it.category) }
                ?: if (initialHandymanMode) RepairServiceCategory.GENERAL else RepairServiceCategory.PLUMBING
        )
    }
    val selectedSubIds = remember(initialSubServiceIds) {
        mutableStateListOf<String>().apply { addAll(initialSubServiceIds) }
    }
    var urgency by remember(sourceTicket, initialOrderToRepeat) {
        mutableStateOf(
            initialOrderToRepeat?.urgency
                ?: sourceTicket?.let { RepairUrgency.fromTicketPriority(it.priority) }
                ?: RepairUrgency.NORMAL
        )
    }
    var preferredTimeSlot by remember(initialOrderToRepeat) {
        mutableStateOf(initialOrderToRepeat?.preferredTimeSlot?.ifBlank { null } ?: REPAIR_TIME_SLOT_OPTIONS.first())
    }
    var selectedUnitId by remember(currentResidentUnit, units, sourceTicket, initialOrderToRepeat) {
        mutableStateOf(
            initialOrderToRepeat?.unitId?.takeIf { id -> units.any { it.id == id } }
                ?: sourceTicket?.unitId
                ?: currentResidentUnit?.id
                ?: units.firstOrNull()?.id
        )
    }
    val prefilledSubItems = remember(initialSubServiceIds) {
        initialSubServiceIds.mapNotNull { ServiceSuperappCatalog.subServiceById(it) }
    }
    var title by remember(sourceTicket, initialOrderToRepeat, prefilledSubItems) {
        mutableStateOf(
            initialOrderToRepeat?.title
                ?: sourceTicket?.title
                ?: if (prefilledSubItems.isNotEmpty()) ServiceSuperappCatalog.buildDefaultTitleForSelection(prefilledSubItems, serviceCategory) else ""
        )
    }
    var description by remember(sourceTicket, initialOrderToRepeat) {
        mutableStateOf(
            initialOrderToRepeat?.description?.substringBefore("• بسته آچار فرانسه")?.substringBefore("• برآورد شفاف")?.trim()
                ?: sourceTicket?.description
                ?: ""
        )
    }

    var enableRecurring by remember { mutableStateOf(false) }
    var recurringIntervalDays by remember { mutableIntStateOf(30) }
    var preferredTechId by remember { mutableStateOf<String?>(null) }

    val selectedSubServices = remember(selectedSubIds.toList()) {
        selectedSubIds.mapNotNull { ServiceSuperappCatalog.subServiceById(it) }
    }
    val currentCategoryMeta = remember(serviceCategory) {
        ServiceSuperappCatalog.categoryMeta(serviceCategory)
    }
    val estimate = remember(selectedSubServices, serviceCategory, urgency) {
        ServiceSuperappCatalog.estimateBundle(selectedSubServices, serviceCategory, urgency)
    }
    val targetCategoryKeys = remember(selectedSubServices, serviceCategory) {
        if (selectedSubServices.isNotEmpty()) selectedSubServices.map { it.categoryKey }.toSet()
        else setOf(serviceCategory)
    }
    val matchedTechnicians = remember(availableTechnicians, targetCategoryKeys) {
        ServiceSuperappCatalog.matchTopTechnicians(availableTechnicians, targetCategoryKeys, maxResults = 3)
    }
    val filteredCategoryOptions = remember(categorySearch) {
        val q = categorySearch.trim().lowercase()
        if (q.isBlank()) RepairServiceCategory.OPTIONS
        else RepairServiceCategory.OPTIONS.filter { (key, label) ->
            label.lowercase().contains(q) || RepairServiceCategory.groupLabel(key).lowercase().contains(q)
        }
    }
    val availableSubServices = remember(handymanMode, serviceCategory) {
        if (handymanMode) {
            ServiceSuperappCatalog.allSubServices.filter { it.allowInHandymanBundle }
        } else {
            ServiceSuperappCatalog.categoryMeta(serviceCategory).subServices
        }
    }

    val effectiveTitle = title.trim().ifBlank {
        ServiceSuperappCatalog.buildDefaultTitleForSelection(selectedSubServices, serviceCategory)
    }

    fun submitOrder() {
        val techNote = preferredTechId?.let { id ->
            availableTechnicians.firstOrNull { it.id == id }?.let { "\n• متخصص پیشنهادی: ${it.fullName}" }
        }.orEmpty()
        val composedDesc = ServiceSuperappCatalog.composeOrderDescription(
            userDescription = description + techNote,
            estimate = estimate,
            formatCurrency = formatCurrency
        )
        if (enableRecurring && onCreateRecurringSchedule != null) {
            onCreateRecurringSchedule(
                effectiveTitle,
                serviceCategory,
                recurringIntervalDays,
                estimate.suggestedEstimatedCost,
                composedDesc
            )
        }
        if (onSubmitWithEstimate != null) {
            onSubmitWithEstimate(
                selectedUnitId,
                scope,
                serviceCategory,
                effectiveTitle,
                composedDesc,
                preferredTimeSlot,
                urgency,
                estimate.suggestedEstimatedCost
            )
        } else {
            onSubmit(
                selectedUnitId,
                scope,
                serviceCategory,
                effectiveTitle,
                composedDesc,
                preferredTimeSlot,
                urgency
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 580.dp)
                .heightIn(max = 820.dp)
                .testTag("create_repair_order_wizard_dialog")
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                sourceTicket != null -> "تبدیل گزارش به سفارش تعمیر"
                                initialOrderToRepeat != null -> "تکرار سفارش و برنامه‌ریزی دوره‌ای"
                                handymanMode -> "ویزارد پکیج آچار فرانسه"
                                else -> "ثبت سفارش سوپراپ خدمات"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "گام ${PersianDateUtil.formatInt(currentStep + 1)} از ۳",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "بستن")
                    }
                }

                // Step indicator pills
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("۱. انتخاب خدمت", "۲. زمان و برآورد", "۳. تطبیق و تأیید").forEachIndexed { idx, label ->
                        FilterChip(
                            selected = currentStep == idx,
                            onClick = { currentStep = idx },
                            label = { Text(label, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("wizard_step_tab_$idx")
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { (currentStep + 1) / 3f },
                    modifier = Modifier.fillMaxWidth()
                )

                AnimatedContent(
                    targetState = currentStep,
                    transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                    label = "wizard_step_content",
                    modifier = Modifier.weight(1f, fill = false)
                ) { step ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        when (step) {
                            0 -> {
                                // Handyman Bundle Mode toggle
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (handymanMode) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { handymanMode = !handymanMode }
                                        .testTag("wizard_handyman_mode_toggle")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                            Icon(Icons.Default.Handyman, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            Column {
                                                Text("حالت پکیج آچار فرانسه", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                                Text("انتخاب چند خرده‌کاری با ۱۰ تا ۱۵٪ تخفیف بسته‌ای", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        Switch(checked = handymanMode, onCheckedChange = { handymanMode = it })
                                    }
                                }

                                Text("حوزه سفارش:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = scope == RepairOrderScope.COMMON_AREA,
                                        onClick = { scope = RepairOrderScope.COMMON_AREA },
                                        label = { Text("مشاعات ساختمان") },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("repair_scope_common")
                                    )
                                    FilterChip(
                                        selected = scope == RepairOrderScope.PRIVATE_UNIT,
                                        onClick = { scope = RepairOrderScope.PRIVATE_UNIT },
                                        label = { Text("اختصاصی واحد") },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("repair_scope_private")
                                    )
                                }

                                if (currentRole == UserRole.MANAGER && units.isNotEmpty() && scope == RepairOrderScope.PRIVATE_UNIT) {
                                    Text("انتخاب واحد مربوطه:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        units.take(24).forEach { unit ->
                                            FilterChip(
                                                selected = selectedUnitId == unit.id,
                                                onClick = { selectedUnitId = unit.id },
                                                label = { Text("واحد ${PersianDateUtil.formatInt(unit.unitNumber)}") },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            )
                                        }
                                    }
                                }

                                if (!handymanMode) {
                                    OutlinedTextField(
                                        value = categorySearch,
                                        onValueChange = { categorySearch = it },
                                        placeholder = { Text("جستجو در ۱۴ دسته خدماتی...") },
                                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        filteredCategoryOptions.forEach { (key, label) ->
                                            FilterChip(
                                                selected = serviceCategory == key,
                                                onClick = {
                                                    serviceCategory = key
                                                    selectedSubIds.removeAll { id ->
                                                        ServiceSuperappCatalog.subServiceById(id)?.categoryKey != key
                                                    }
                                                },
                                                leadingIcon = {
                                                    Icon(repairServiceCategoryIcon(key), contentDescription = null, modifier = Modifier.size(16.dp))
                                                },
                                                label = { Text(label, fontSize = 11.sp) },
                                                modifier = Modifier.heightIn(min = 48.dp).testTag("wizard_category_chip_$key")
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = if (handymanMode) "انتخاب اقلام آچار فرانسه (${PersianDateUtil.formatInt(selectedSubIds.size)} مورد انتخاب‌شده):"
                                    else "زیرخدمات پیشنهادی «${currentCategoryMeta.title}»:",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    availableSubServices.forEach { sub ->
                                        val isSelected = sub.id in selectedSubIds
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = {
                                                if (isSelected) selectedSubIds.remove(sub.id)
                                                else {
                                                    if (!handymanMode && selectedSubIds.size >= 1) {
                                                        // در حالت عادی هم امکان چندانتخاب وجود دارد و خودکار به آچار فرانسه ارتقا می‌یابد
                                                        selectedSubIds.add(sub.id)
                                                    } else {
                                                        selectedSubIds.add(sub.id)
                                                    }
                                                    if (title.isBlank()) title = sub.title
                                                }
                                            },
                                            leadingIcon = if (isSelected) {
                                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                            } else null,
                                            label = { Text(sub.title, fontSize = 11.sp) },
                                            modifier = Modifier.heightIn(min = 48.dp).testTag("wizard_sub_chip_${sub.id}")
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = title,
                                    onValueChange = { title = it },
                                    label = { Text("عنوان سفارش (اختیاری در صورت انتخاب زیرخدمت)") },
                                    placeholder = { Text(ServiceSuperappCatalog.buildDefaultTitleForSelection(selectedSubServices, serviceCategory)) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("repair_order_title_input")
                                )

                                OutlinedTextField(
                                    value = description,
                                    onValueChange = { description = it },
                                    label = { Text("شرح کامل مشکل، محل دقیق و توضیحات") },
                                    minLines = 2,
                                    modifier = Modifier.fillMaxWidth().testTag("repair_order_desc_input")
                                )
                            }

                            1 -> {
                                Text("فوریت اجرا:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        RepairUrgency.NORMAL to "عادی",
                                        RepairUrgency.HIGH to "فوری (+۲۵٪)",
                                        RepairUrgency.EMERGENCY to "اورژانسی (+۵۰٪)"
                                    ).forEach { (key, label) ->
                                        FilterChip(
                                            selected = urgency == key,
                                            onClick = { urgency = key },
                                            label = { Text(label, fontSize = 11.sp) },
                                            modifier = Modifier.heightIn(min = 48.dp).testTag("wizard_urgency_$key")
                                        )
                                    }
                                }

                                Text("بازه زمانی پیشنهادی حضور:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    REPAIR_TIME_SLOT_OPTIONS.forEach { slot ->
                                        FilterChip(
                                            selected = preferredTimeSlot == slot,
                                            onClick = { preferredTimeSlot = slot },
                                            label = { Text(slot, fontSize = 11.sp) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    }
                                }

                                TransparentEstimateCard(estimate = estimate, formatCurrency = formatCurrency)
                                InsuranceWarrantyBadgeCard(
                                    warrantyDays = estimate.warrantyDays,
                                    insuranceSummary = currentCategoryMeta.insuranceSummary
                                )

                                if (onCreateRecurringSchedule != null) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        modifier = Modifier.fillMaxWidth().testTag("wizard_recurring_card")
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                                    Icon(Icons.Default.Repeat, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                    Column {
                                                        Text("تکرار خودکار و سفارش دوره‌ای", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                                        Text("ثبت هم‌زمان در تقویم سرویس‌های دوره‌ای ساختمان", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                }
                                                Switch(
                                                    checked = enableRecurring,
                                                    onCheckedChange = { enableRecurring = it },
                                                    modifier = Modifier.testTag("wizard_recurring_switch")
                                                )
                                            }
                                            if (enableRecurring) {
                                                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    RECURRING_INTERVAL_OPTIONS.forEach { (days, label) ->
                                                        FilterChip(
                                                            selected = recurringIntervalDays == days,
                                                            onClick = { recurringIntervalDays = days },
                                                            label = { Text(label, fontSize = 11.sp) },
                                                            modifier = Modifier.heightIn(min = 48.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            else -> {
                                Text(
                                    text = "تطبیق هوشمند با بهترین متخصصین تأییدشده:",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                if (matchedTechnicians.isEmpty()) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "سفارش پس از ثبت به‌صورت هوشمند برای تمام متخصصین فعال این حیطه اعلان خواهد شد.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                } else {
                                    matchedTechnicians.forEach { rec ->
                                        MatchedTechnicianPreviewCard(
                                            recommendation = rec,
                                            isSelected = preferredTechId == rec.technician.id,
                                            onSelect = if (currentRole == UserRole.MANAGER) {
                                                {
                                                    preferredTechId = if (preferredTechId == rec.technician.id) null else rec.technician.id
                                                }
                                            } else null
                                        )
                                    }
                                }

                                HorizontalDivider()

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("خلاصه نهایی سفارش", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        Text("عنوان: $effectiveTitle", style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            "دسته: ${RepairServiceCategory.persianLabel(serviceCategory)} • حوزه: ${RepairOrderScope.persianLabel(scope)}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            "زمان: $preferredTimeSlot • فوریت: ${RepairUrgency.persianLabel(urgency)}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        if (estimate.isHandymanBundle) {
                                            Text(
                                                "بسته آچار فرانسه: ${PersianDateUtil.formatInt(estimate.items.size)} خدمت (${PersianDateUtil.formatInt(estimate.discountPercent)}٪ تخفیف)",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Text(
                                            "برآورد: ${formatCurrency(estimate.discountedMin)} تا ${formatCurrency(estimate.discountedMax)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (enableRecurring) {
                                            Text(
                                                "تکرار خودکار: هر ${PersianDateUtil.formatInt(recurringIntervalDays)} روز یک‌بار",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                                InsuranceWarrantyBadgeCard(
                                    warrantyDays = estimate.warrantyDays,
                                    insuranceSummary = currentCategoryMeta.insuranceSummary
                                )
                            }
                        }
                    }
                }

                // Bottom navigation controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (currentStep == 0) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("انصراف")
                        }
                    } else {
                        OutlinedButton(
                            onClick = { currentStep-- },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("wizard_prev_button")
                        ) {
                            Text("مرحله قبل")
                        }
                    }

                    if (currentStep < 2) {
                        Button(
                            onClick = { currentStep++ },
                            modifier = Modifier.weight(1.3f).heightIn(min = 48.dp).testTag("wizard_next_button")
                        ) {
                            Text("مرحله بعد", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(
                            onClick = { submitOrder() },
                            modifier = Modifier.weight(1.4f).heightIn(min = 48.dp).testTag("submit_repair_order_button")
                        ) {
                            Text("ثبت نهایی سفارش", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
