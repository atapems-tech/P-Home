package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.RepairServiceCategory
import com.example.data.model.ServiceOfferEntity
import com.example.data.model.UnitEntity
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.StatusSuccessContainer

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ServiceOfferEditorDialog(
    existing: ServiceOfferEntity?,
    defaultCategory: String,
    formatCurrency: (Long) -> String,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        description: String,
        serviceCategory: String,
        originalPrice: Long,
        discountedPrice: Long,
        discountPercent: Int,
        promoCode: String,
        termsNote: String,
        maxRedemptions: Int,
        validDays: Int
    ) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var category by remember { mutableStateOf(existing?.serviceCategory ?: defaultCategory) }
    var originalPriceText by remember { mutableStateOf(existing?.originalPrice?.takeIf { it > 0L }?.toString() ?: "") }
    var discountPercent by remember { mutableIntStateOf(existing?.discountPercent ?: 20) }
    var promoCode by remember { mutableStateOf(existing?.promoCode ?: "") }
    var termsNote by remember { mutableStateOf(existing?.termsNote ?: "") }
    var maxRedemptionsText by remember { mutableStateOf((existing?.maxRedemptions ?: 10).toString()) }
    var validDays by remember { mutableIntStateOf(14) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val origPrice = originalPriceText.trim().toLongOrNull() ?: 0L
    val computedDiscounted = ((origPrice * (100 - discountPercent)) / 100.0).toLong().coerceAtLeast(0L)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existing == null) "انتشار آگهی خدمت تخفیف‌دار" else "ویرایش آگهی تخفیف‌دار",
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
                    onValueChange = { title = it; errorMsg = null },
                    label = { Text("عنوان خدمت تخفیف‌دار *") },
                    placeholder = { Text("مثلاً سرویس کامل کولر گازی و پکیج") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("offer_editor_title_input")
                )

                Text("رشته تخصصی:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RepairServiceCategory.OPTIONS.forEach { (key, label) ->
                        FilterChip(
                            selected = category == key,
                            onClick = { category = key },
                            label = { Text(label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                MoneyAmountTextField(
                    value = originalPriceText,
                    onValueChange = { originalPriceText = it; errorMsg = null },
                    label = { Text("تعرفه عادی (تومان) *") },
                    modifier = Modifier.testTag("offer_editor_price_input")
                )

                Text("درصد تخفیف ویژه:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(10, 15, 20, 25, 30, 40, 50).forEach { pct ->
                        FilterChip(
                            selected = discountPercent == pct,
                            onClick = { discountPercent = pct },
                            label = { Text("${pct}%") },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("offer_discount_pct_$pct")
                        )
                    }
                }

                if (origPrice > 0L) {
                    Surface(shape = RoundedCornerShape(10.dp), color = StatusSuccessContainer, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "مبلغ نهایی برای ساکن با ${discountPercent}٪ تخفیف: ${formatCurrency(computedDiscounted)}",
                            color = OnStatusSuccessContainer,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = promoCode,
                        onValueChange = { promoCode = it.uppercase() },
                        label = { Text("کد تخفیف") },
                        placeholder = { Text("BAHAR20") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("offer_editor_promo_input")
                    )
                    OutlinedTextField(
                        value = maxRedemptionsText,
                        onValueChange = { maxRedemptionsText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("ظرفیت (واحد)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("offer_editor_quota_input")
                    )
                }

                Text("مدت اعتبار آگهی:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(7 to "۷ روز", 14 to "۱۴ روز", 30 to "۳۰ روز", 0 to "نامحدود").forEach { (days, lbl) ->
                        FilterChip(
                            selected = validDays == days,
                            onClick = { validDays = days },
                            label = { Text(lbl) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("شرح جزئیات سرویس") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("offer_editor_desc_input")
                )

                OutlinedTextField(
                    value = termsNote,
                    onValueChange = { termsNote = it },
                    label = { Text("شرایط و توضیحات (اختیاری)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                errorMsg?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedTitle = title.trim()
                    if (trimmedTitle.isBlank()) {
                        errorMsg = "لطفاً عنوان خدمت تخفیف‌دار را وارد کنید."
                        return@Button
                    }
                    if (origPrice <= 0L || computedDiscounted <= 0L) {
                        errorMsg = "لطفاً تعرفه عادی معتبر (بیشتر از صفر) وارد کنید."
                        return@Button
                    }
                    val quota = (maxRedemptionsText.toIntOrNull() ?: 10).coerceIn(1, 500)
                    onSave(
                        trimmedTitle,
                        description.trim(),
                        category,
                        origPrice,
                        computedDiscounted,
                        discountPercent,
                        promoCode.trim(),
                        termsNote.trim(),
                        quota,
                        validDays
                    )
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("offer_editor_save_button")
            ) {
                Text(if (existing == null) "انتشار در تابلو" else "ذخیره تغییرات")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("انصراف")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ServiceOfferBookingDialog(
    offer: ServiceOfferEntity,
    units: List<UnitEntity>,
    currentUnit: UnitEntity?,
    isManager: Boolean,
    formatCurrency: (Long) -> String,
    onDismiss: () -> Unit,
    onConfirmBook: (targetUnit: UnitEntity?, preferredTimeSlot: String, note: String) -> Unit
) {
    var selectedUnitId by remember { mutableStateOf(currentUnit?.id ?: units.firstOrNull()?.id) }
    var preferredSlot by remember { mutableStateOf("صبح (۹ تا ۱۳)") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("رزرو خدمت با ${offer.discountPercent}٪ تخفیف", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(offer.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Surface(shape = RoundedCornerShape(10.dp), color = StatusSuccessContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "هزینه برآوردشده با تخفیف: ${formatCurrency(offer.discountedPrice)} • سرویس‌کار: ${offer.technicianName}",
                        color = OnStatusSuccessContainer,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                if (isManager) {
                    Text("انتخاب واحد یا مشاعات:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = selectedUnitId == null,
                            onClick = { selectedUnitId = null },
                            label = { Text("مشاعات ساختمان") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        units.take(12).forEach { unit ->
                            FilterChip(
                                selected = selectedUnitId == unit.id,
                                onClick = { selectedUnitId = unit.id },
                                label = { Text("واحد ${unit.unitNumber}") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                } else if (currentUnit != null) {
                    Text(
                        text = "ثبت برای واحد ${currentUnit.unitNumber} (${currentUnit.residentName})",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Text("بازه زمانی حضور سرویس‌کار:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("صبح (۹ تا ۱۳)", "بعدازظهر (۱۳ تا ۱۷)", "عصر (۱۷ تا ۲۱)").forEach { slot ->
                        FilterChip(
                            selected = preferredSlot == slot,
                            onClick = { preferredSlot = slot },
                            label = { Text(slot) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("توضیح یا شماره تماس هماهنگی (اختیاری)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("offer_booking_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val unit = if (isManager) units.find { it.id == selectedUnitId } else currentUnit
                    onConfirmBook(unit, preferredSlot, note.trim())
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_book_service_offer")
            ) {
                Text("تأیید و ارسال سفارش")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("انصراف")
            }
        }
    )
}

@Composable
fun ServiceOfferModalDialogsHost(
    state: AppModalDialogsState,
    onStateChange: (AppModalDialogsState) -> Unit,
    viewModel: com.example.ui.viewmodel.BuildingViewModel,
    currentRole: com.example.ui.viewmodel.UserRole,
    currentTechnician: com.example.data.model.TechnicianEntity?,
    units: List<UnitEntity>,
    currentResidentUnit: UnitEntity?
) {
    if (state.showServiceOfferEditorDialog) {
        val defaultCat = currentTechnician?.specialtiesList()?.firstOrNull() ?: "GENERAL"
        ServiceOfferEditorDialog(
            existing = state.editingServiceOffer,
            defaultCategory = defaultCat,
            formatCurrency = { viewModel.formatCurrency(it) },
            onDismiss = {
                onStateChange(state.copy(showServiceOfferEditorDialog = false, editingServiceOffer = null))
            },
            onSave = { title, desc, cat, orig, disc, pct, code, terms, quota, days ->
                viewModel.publishServiceOffer(
                    existing = state.editingServiceOffer,
                    title = title,
                    description = desc,
                    serviceCategory = cat,
                    originalPrice = orig,
                    discountedPrice = disc,
                    discountPercent = pct,
                    promoCode = code,
                    termsNote = terms,
                    maxRedemptions = quota,
                    validDays = days
                )
                onStateChange(state.copy(showServiceOfferEditorDialog = false, editingServiceOffer = null))
            }
        )
    }

    state.bookingServiceOffer?.let { offer ->
        ServiceOfferBookingDialog(
            offer = offer,
            units = units,
            currentUnit = currentResidentUnit,
            isManager = currentRole == com.example.ui.viewmodel.UserRole.MANAGER,
            formatCurrency = { viewModel.formatCurrency(it) },
            onDismiss = { onStateChange(state.copy(bookingServiceOffer = null)) },
            onConfirmBook = { unit, slot, note ->
                viewModel.bookServiceOffer(offer, unit, slot, note) {
                    onStateChange(state.copy(bookingServiceOffer = null))
                }
            }
        )
    }
}
