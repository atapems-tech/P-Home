package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.GlassTier
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.MoneyAmountTextField
import com.example.ui.components.glassInnerWell

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun InitialSetupChargeRulesCard(
    calculationFormula: String,
    onCalculationFormulaChange: (String) -> Unit,
    baseAmountText: String,
    onBaseAmountChange: (String) -> Unit,
    ratePerSqmText: String,
    onRatePerSqmChange: (String) -> Unit,
    ratePerPersonText: String,
    onRatePerPersonChange: (String) -> Unit,
    periodName: String,
    onPeriodNameChange: (String) -> Unit,
    rules: String,
    onRulesChange: (String) -> Unit
) {
    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        tier = GlassTier.DENSE,
        accentTint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                            Color.Transparent
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .glassInnerWell(RoundedCornerShape(10.dp), accentTint = MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Calculate, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                }
                Text(
                    text = "۳. فرمول شارژ و آیین‌نامه",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("BY_AREA" to "متراژی", "FIXED" to "ثابت", "BY_PERSON_COUNT" to "نفری", "COMPOSITE" to "ترکیبی").forEach { (key, label) ->
                    FilterChip(
                        selected = calculationFormula == key,
                        onClick = { onCalculationFormulaChange(key) },
                        label = { Text(label) },
                        leadingIcon = if (calculationFormula == key) {
                            { Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null
                    )
                }
            }
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MoneyAmountTextField(
                    value = baseAmountText,
                    onValueChange = onBaseAmountChange,
                    label = { Text("شارژ پایه (تومان)") },
                    modifier = Modifier.testTag("setup_base_charge_input")
                )
                if (calculationFormula == "BY_AREA" || calculationFormula == "COMPOSITE") {
                    MoneyAmountTextField(
                        value = ratePerSqmText,
                        onValueChange = onRatePerSqmChange,
                        label = { Text("نرخ هر متر (تومان)") },
                        modifier = Modifier.testTag("setup_rate_sqm_input")
                    )
                }
                if (calculationFormula == "BY_PERSON_COUNT" || calculationFormula == "COMPOSITE") {
                    MoneyAmountTextField(
                        value = ratePerPersonText,
                        onValueChange = onRatePerPersonChange,
                        label = { Text("نرخ هر نفر (تومان)") },
                        modifier = Modifier.testTag("setup_rate_person_input")
                    )
                }
            }
            OutlinedTextField(
                value = periodName,
                onValueChange = onPeriodNameChange,
                label = { Text("عنوان دوره مالی اول") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = rules,
                onValueChange = onRulesChange,
                label = { Text("قوانین و مقررات مشاعات") },
                leadingIcon = { Icon(Icons.Default.Gavel, contentDescription = null) },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
internal fun InitialSetupCloudRecoveryCard(
    isCloudConnected: Boolean,
    isDiscoveringCloudBuilding: Boolean,
    onRecoverFromCloud: () -> Unit,
    onJoinWithInviteClick: () -> Unit
) {
    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        tier = GlassTier.DENSE,
        accentTint = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.10f),
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.03f),
                            Color.Transparent
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .glassInnerWell(RoundedCornerShape(10.dp), accentTint = MaterialTheme.colorScheme.secondary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.CloudSync, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                }
                Text(
                    text = "اتصال از گوشی جدید یا ساختمان موجود",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = if (isCloudConnected) {
                    "اگر قبلاً ساختمانی با همین حساب گوگل ثبت کرده‌اید آن را بازیابی کنید، یا با کد/لینک دعوت مدیر به مجتمع دیگری بپیوندید."
                } else {
                    "اگر قصد پیوستن به ساختمان ثبت‌شده توسط مدیر دیگر را دارید، با کد یا لینک دعوت عضو شوید."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (isCloudConnected) {
                Button(
                    onClick = onRecoverFromCloud,
                    enabled = !isDiscoveringCloudBuilding,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_setup_recover_cloud")
                ) {
                    if (isDiscoveringCloudBuilding) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "در حال جست‌وجو و بازیابی از حساب گوگل...",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "بازیابی ساختمان قبلی از حساب گوگل",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            OutlinedButton(
                onClick = onJoinWithInviteClick,
                enabled = !isDiscoveringCloudBuilding,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_setup_join_invite")
            ) {
                Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "عضویت با کد یا لینک دعوت مدیر",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
