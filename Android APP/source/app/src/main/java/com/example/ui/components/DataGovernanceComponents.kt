package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.UnitEntity
import com.example.data.security.AccessEntitlement
import com.example.data.security.AccessEvaluation
import com.example.data.security.AccessLockReason
import com.example.data.security.DataAccessPolicyEngine
import com.example.data.security.DataGovernancePolicy
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import com.example.util.PersianDateUtil

/**
 * کپسول مینیمال شیشه‌ای برای نمایش شماره تماس ماسک‌شده تکنسین همراه با دکمه بازگشایی قفل
 */
@Composable
fun MaskedContactBadge(
    rawPhone: String,
    evaluation: AccessEvaluation,
    onUnlockClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "masked_contact_badge"
) {
    val masked = remember(rawPhone) { DataAccessPolicyEngine.maskPhoneNumberPersian(rawPhone) }
    val interaction = remember { MutableInteractionSource() }
    val accent = if (evaluation.reason == AccessLockReason.REGISTRATION_FEE_REQUIRED) {
        StatusWarning
    } else {
        MaterialTheme.colorScheme.primary
    }

    LiquidGlassCard(
        shape = RoundedCornerShape(14.dp),
        tier = GlassTier.SUBTLE,
        accentTint = accent,
        modifier = modifier
            .pressScaleFeedback(interaction)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onUnlockClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .glassInnerWell(RoundedCornerShape(9.dp), accentTint = accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "شماره تماس قفل شده است",
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = masked,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = evaluation.badgeLabel.ifBlank { "قفل دسترسی" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = accent.copy(alpha = 0.14f),
                border = BorderStroke(0.8.dp, accent.copy(alpha = 0.35f))
            ) {
                Text(
                    text = evaluation.actionLabel.ifBlank { "بازگشایی" },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

/**
 * بنر مینیمال شیشه‌ای برای نمایش کد تخفیف و تعرفه قفل‌شده در تابلو پیشنهادهای ویژه
 */
@Composable
fun MaskedOfferLockBanner(
    evaluation: AccessEvaluation,
    onUnlockClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "masked_offer_lock_banner"
) {
    val interaction = remember { MutableInteractionSource() }
    LiquidGlassCard(
        shape = RoundedCornerShape(12.dp),
        tier = GlassTier.SUBTLE,
        accentTint = StatusWarning,
        modifier = modifier
            .fillMaxWidth()
            .pressScaleFeedback(interaction)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onUnlockClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "پیشنهاد قفل‌شده",
                tint = StatusWarning,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "تعرفه، کد تخفیف و رزرو با پرداخت ثبت‌نام اولیه باز می‌شود",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = StatusWarningContainer
            ) {
                Text(
                    text = "بازگشایی",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = OnStatusWarningContainer,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                )
            }
        }
    }
}

/**
 * پنجره توضیح شفاف دلیل قفل و هدایت مستقیم کاربر به پرداخت هزینه ثبت‌نام یا ثبت سفارش تعمیر
 */
@Composable
fun DataAccessUnlockDialog(
    evaluation: AccessEvaluation,
    registrationFeeAmount: Long,
    isRegistrationFeePaid: Boolean,
    subjectTitle: String,
    onDismiss: () -> Unit,
    onPayRegistrationFee: () -> Unit,
    onCreateRepairOrder: () -> Unit
) {
    val isFeeGate = evaluation.reason == AccessLockReason.REGISTRATION_FEE_REQUIRED
    val isOrderGate = evaluation.reason == AccessLockReason.ACTIVE_ORDER_REQUIRED
    val accent = if (isFeeGate) StatusWarning else MaterialTheme.colorScheme.primary

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("data_access_unlock_dialog"),
        icon = {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .glassInnerWell(RoundedCornerShape(14.dp), accentTint = accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isFeeGate) Icons.Default.Payments else Icons.Default.Shield,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
        },
        title = {
            Text(
                text = when (evaluation.reason) {
                    AccessLockReason.REGISTRATION_FEE_REQUIRED -> "بازگشایی دسترسی با ثبت‌نام اولیه"
                    AccessLockReason.ACTIVE_ORDER_REQUIRED -> "نیاز به سفارش تعمیر فعال"
                    else -> "محدودیت حریم خصوصی ساختمان"
                },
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
                if (subjectTitle.isNotBlank()) {
                    Text(
                        text = subjectTitle,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = evaluation.explanation,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (isFeeGate || isOrderGate) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            UnlockStepRow(
                                completed = isRegistrationFeePaid,
                                title = "۱. پرداخت و تأیید هزینه ثبت‌نام اولیه",
                                subtitle = PersianDateUtil.formatCurrencyToman(registrationFeeAmount) +
                                    " — بازگشایی کد تخفیف و تعرفه پیشنهادها"
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            UnlockStepRow(
                                completed = false,
                                title = "۲. ثبت و پذیرش سفارش تعمیر فعال",
                                subtitle = "بازگشایی موقت شماره تماس مستقیم همان تکنسین"
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            when (evaluation.reason) {
                AccessLockReason.REGISTRATION_FEE_REQUIRED -> {
                    Button(
                        onClick = onPayRegistrationFee,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("unlock_dialog_pay_registration_button")
                    ) {
                        Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ثبت فیش ثبت‌نام", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
                AccessLockReason.ACTIVE_ORDER_REQUIRED -> {
                    Button(
                        onClick = onCreateRepairOrder,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("unlock_dialog_create_order_button")
                    ) {
                        Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ثبت سفارش تعمیر", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
                else -> {
                    Button(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("متوجه شدم")
                    }
                }
            }
        },
        dismissButton = {
            if (isFeeGate || isOrderGate) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("بستن")
                }
            }
        }
    )
}

@Composable
private fun UnlockStepRow(
    completed: Boolean,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (completed) Icons.Default.CheckCircle else Icons.Default.Lock,
            contentDescription = if (completed) "تکمیل‌شده" else "در انتظار انجام",
            tint = if (completed) StatusSuccess else StatusWarning,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (completed) StatusSuccess else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * پنل تنظیمات سیاست‌های حاکمیت داده و مجوزهای واحدها ویژه مدیر ساختمان
 */
@Composable
fun DataGovernancePolicyDialog(
    currentPolicy: DataGovernancePolicy,
    units: List<UnitEntity>,
    entitlements: Map<String, AccessEntitlement>,
    onDismiss: () -> Unit,
    onSavePolicy: (DataGovernancePolicy) -> Unit,
    onToggleUnitEntitlement: (unit: UnitEntity, paid: Boolean) -> Unit,
    onBulkApproveExistingUnits: () -> Unit
) {
    var reqFeeOffers by remember(currentPolicy) { mutableStateOf(currentPolicy.requireRegistrationFeeForOffers) }
    var reqFeeTechPhone by remember(currentPolicy) { mutableStateOf(currentPolicy.requireRegistrationFeeForTechPhone) }
    var reqActiveOrderPhone by remember(currentPolicy) { mutableStateOf(currentPolicy.requireActiveOrderForTechPhone) }
    var hideOtherUnitsPii by remember(currentPolicy) { mutableStateOf(currentPolicy.hideOtherUnitsPiiFromResidents) }
    var feeAmountText by remember(currentPolicy) { mutableStateOf(currentPolicy.registrationFeeAmount.toString()) }
    var graceHoursText by remember(currentPolicy) { mutableStateOf(currentPolicy.postOrderContactGraceHours.toString()) }

    val approvedCount = remember(units, entitlements) {
        units.count { entitlements[it.id]?.registrationFeePaid == true }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("data_governance_policy_dialog"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PrivacyTip,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "سیاست‌های دسترسی و حریم خصوصی",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "کنترل دولایه دسترسی به شماره تکنسین‌ها، کدهای تخفیف و اطلاعات شخصی ساکنان در رابط کاربری و فضای ابری.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                GovernanceSwitchRow(
                    title = "قفل شماره تکنسین تا پرداخت ثبت‌نام",
                    checked = reqFeeTechPhone,
                    onCheckedChange = { reqFeeTechPhone = it },
                    testTag = "gov_switch_fee_tech_phone"
                )
                GovernanceSwitchRow(
                    title = "قفل شماره تکنسین تا سفارش فعال",
                    checked = reqActiveOrderPhone,
                    onCheckedChange = { reqActiveOrderPhone = it },
                    testTag = "gov_switch_order_tech_phone"
                )
                GovernanceSwitchRow(
                    title = "قفل کد تخفیف و تعرفه پیشنهادها",
                    checked = reqFeeOffers,
                    onCheckedChange = { reqFeeOffers = it },
                    testTag = "gov_switch_fee_offers"
                )
                GovernanceSwitchRow(
                    title = "مخفی‌سازی اطلاعات سایر واحدها از ساکنان",
                    checked = hideOtherUnitsPii,
                    onCheckedChange = { hideOtherUnitsPii = it },
                    testTag = "gov_switch_hide_other_pii"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = feeAmountText,
                        onValueChange = { feeAmountText = it.filter { ch -> ch.isDigit() }.take(9) },
                        label = { Text("هزینه ثبت‌نام (تومان)", fontSize = 11.sp, maxLines = 1) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("gov_input_registration_fee")
                    )
                    OutlinedTextField(
                        value = graceHoursText,
                        onValueChange = { graceHoursText = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text("گارانتی تماس (ساعت)", fontSize = 11.sp, maxLines = 1) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("gov_input_grace_hours")
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "واحدهای مجاز: ${PersianDateUtil.formatInt(approvedCount)} از ${PersianDateUtil.formatInt(units.size)}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    if (units.isNotEmpty() && approvedCount < units.size) {
                        OutlinedButton(
                            onClick = onBulkApproveExistingUnits,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("gov_bulk_approve_units_button")
                        ) {
                            Text("تأیید دسته‌ای فعال‌ها", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                units.sortedBy { it.unitNumber }.take(30).forEach { unit ->
                    val isPaid = entitlements[unit.id]?.registrationFeePaid == true
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isPaid) StatusSuccessContainer.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "واحد ${PersianDateUtil.formatInt(unit.unitNumber)} • ${unit.residentName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isPaid) "ثبت‌نام تأیید شده" else "در انتظار پرداخت ثبت‌نام",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isPaid) OnStatusSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            Switch(
                                checked = isPaid,
                                onCheckedChange = { onToggleUnitEntitlement(unit, it) },
                                modifier = Modifier.testTag("gov_unit_entitlement_switch_${unit.unitNumber}")
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val updated = DataGovernancePolicy(
                        requireRegistrationFeeForOffers = reqFeeOffers,
                        requireRegistrationFeeForTechPhone = reqFeeTechPhone,
                        requireActiveOrderForTechPhone = reqActiveOrderPhone,
                        registrationFeeAmount = (feeAmountText.toLongOrNull() ?: 500_000L).coerceIn(0L, 100_000_000L),
                        postOrderContactGraceHours = (graceHoursText.toIntOrNull() ?: 48).coerceIn(0, 720),
                        hideOtherUnitsPiiFromResidents = hideOtherUnitsPii,
                        updatedAt = System.currentTimeMillis()
                    )
                    onSavePolicy(updated)
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_save_governance_policy")
            ) {
                Text("ذخیره سیاست‌ها", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("بستن")
            }
        }
    )
}

@Composable
private fun GovernanceSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}
