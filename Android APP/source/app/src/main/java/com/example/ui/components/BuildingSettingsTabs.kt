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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.SquareFoot
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.util.PersianDateUtil

@Composable
internal fun GeneralBuildingSettingsTab(
    name: String,
    onNameChange: (String) -> Unit,
    address: String,
    onAddressChange: (String) -> Unit,
    totalUnitsText: String,
    onTotalUnitsChange: (String) -> Unit,
    totalAreaText: String,
    onTotalAreaChange: (String) -> Unit,
    managerPhone: String,
    onManagerPhoneChange: (String) -> Unit,
    rules: String,
    onRulesChange: (String) -> Unit,
    relaySyncToken: String,
    onCopyRelayToken: () -> Unit
) {
    OutlinedTextField(
        value = name,
        onValueChange = onNameChange,
        label = { Text("نام ساختمان / مجتمع") },
        leadingIcon = { Icon(Icons.Default.Apartment, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().testTag("setting_building_name")
    )

    Spacer(modifier = Modifier.height(10.dp))

    IranProvinceCitySelector(
        address = address,
        onAddressChange = onAddressChange,
        testTagPrefix = "setting"
    )

    Spacer(modifier = Modifier.height(10.dp))

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = totalUnitsText,
            onValueChange = onTotalUnitsChange,
            label = { Text("تعداد کل واحدها") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f)
        )

        OutlinedTextField(
            value = totalAreaText,
            onValueChange = onTotalAreaChange,
            label = { Text("متراژ کل (مترمربع)") },
            leadingIcon = { Icon(Icons.Default.SquareFoot, contentDescription = null) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1.2f)
        )
    }

    Spacer(modifier = Modifier.height(10.dp))

    OutlinedTextField(
        value = managerPhone,
        onValueChange = onManagerPhoneChange,
        label = { Text("شماره تماس مدیر ساختمان") },
        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    )

    Spacer(modifier = Modifier.height(10.dp))

    OutlinedTextField(
        value = rules,
        onValueChange = onRulesChange,
        label = { Text("قوانین و آیین‌نامه داخلی مشاعات ساختمان") },
        leadingIcon = { Icon(Icons.Default.Gavel, contentDescription = null) },
        minLines = 3,
        maxLines = 6,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().testTag("setting_building_rules")
    )

    Spacer(modifier = Modifier.height(10.dp))

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "شناسه یکتای رله و همگام‌سازی", style = MaterialTheme.typography.labelSmall)
                Text(
                    text = relaySyncToken,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            TextButton(onClick = onCopyRelayToken) {
                Text("کپی شناسه", fontSize = 11.sp)
            }
        }
    }
}

@Composable
internal fun ChargeRulesSettingsTab(
    calculationFormula: String,
    onFormulaChange: (String) -> Unit,
    baseAmountText: String,
    onBaseAmountChange: (String) -> Unit,
    ratePerSqmText: String,
    onRatePerSqmChange: (String) -> Unit,
    ratePerPersonText: String,
    onRatePerPersonChange: (String) -> Unit,
    billingCycle: String,
    onBillingCycleChange: (String) -> Unit
) {
    Text(
        text = "نحوه و فرمول محاسبه شارژ ماهانه واحدها",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(bottom = 8.dp)
    )

    val formulas = listOf(
        "BY_AREA" to "بر اساس متراژ واحد",
        "FIXED" to "مبلغ ثابت برای همه",
        "BY_PERSON_COUNT" to "بر اساس تعداد نفرات",
        "COMPOSITE" to "ترکیبی (پایه + متراژ)"
    )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        formulas.forEach { (code, title) ->
            val selected = calculationFormula == code
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                modifier = Modifier.fillMaxWidth().clickable { onFormulaChange(code) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = title,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                    )
                    if (selected) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    MoneyAmountTextField(
        value = baseAmountText,
        onValueChange = onBaseAmountChange,
        label = { Text("مبلغ پایه شارژ (تومان)") },
        leadingIcon = { Icon(Icons.Default.Calculate, contentDescription = null) },
        modifier = Modifier.testTag("setting_base_charge")
    )

    Spacer(modifier = Modifier.height(10.dp))

    MoneyAmountTextField(
        value = ratePerSqmText,
        onValueChange = onRatePerSqmChange,
        label = { Text("نرخ هر متر مربع (تومان)") },
        modifier = Modifier.testTag("setting_rate_per_sqm")
    )

    Spacer(modifier = Modifier.height(10.dp))

    MoneyAmountTextField(
        value = ratePerPersonText,
        onValueChange = onRatePerPersonChange,
        label = { Text("نرخ هر نفر (تومان)") },
        modifier = Modifier.testTag("setting_rate_per_person")
    )

    Spacer(modifier = Modifier.height(10.dp))

    OutlinedTextField(
        value = billingCycle,
        onValueChange = onBillingCycleChange,
        label = { Text("دوره صدور شارژ (مثلاً ماهانه یا فصلی)") },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
internal fun FinancialPeriodSettingsTab(
    periodName: String,
    onPeriodNameChange: (String) -> Unit,
    periodStartDate: String,
    onPeriodStartDateChange: (String) -> Unit,
    periodEndDate: String,
    onPeriodEndDateChange: (String) -> Unit,
    periodStatus: String,
    onPeriodStatusChange: (String) -> Unit
) {
    Text(
        text = "دوره مالی جاری ساختمان",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(bottom = 8.dp)
    )

    OutlinedTextField(
        value = periodName,
        onValueChange = onPeriodNameChange,
        label = { Text("عنوان دوره مالی") },
        placeholder = { Text("مثال: آذر ۱۴۰۵") },
        leadingIcon = { Icon(Icons.Default.DateRange, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_period_name")
    )

    Spacer(modifier = Modifier.height(10.dp))

    val todayJalali = remember { PersianDateUtil.currentJalaliDate() }
    val currentMonthName = remember(todayJalali) {
        "${PersianDateUtil.jalaliMonthName(todayJalali.month)} ${PersianDateUtil.formatInt(todayJalali.year)}"
    }

    FilterChip(
        selected = false,
        onClick = {
            val firstDay = PersianDateUtil.formatJalaliDate(
                PersianDateUtil.JalaliDate(todayJalali.year, todayJalali.month, 1)
            )
            val lastDay = PersianDateUtil.formatJalaliDate(
                PersianDateUtil.JalaliDate(
                    todayJalali.year,
                    todayJalali.month,
                    PersianDateUtil.daysInJalaliMonth(todayJalali.year, todayJalali.month)
                )
            )
            if (periodName.isBlank()) onPeriodNameChange(currentMonthName)
            onPeriodStartDateChange(firstDay)
            onPeriodEndDateChange(lastDay)
        },
        label = { Text("انتخاب سریع: $currentMonthName", fontSize = 11.sp) },
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("settings_period_quick_current_month")
    )

    Spacer(modifier = Modifier.height(6.dp))

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PersianDatePickerField(
            label = "تاریخ شروع",
            value = periodStartDate,
            onDateSelected = onPeriodStartDateChange,
            placeholder = "انتخاب تاریخ شروع",
            modifier = Modifier.testTag("settings_period_start")
        )

        PersianDatePickerField(
            label = "تاریخ پایان",
            value = periodEndDate,
            onDateSelected = onPeriodEndDateChange,
            placeholder = "انتخاب تاریخ پایان",
            presets = ShamsiDatePresets.future,
            modifier = Modifier.testTag("settings_period_end")
        )
    }

    Spacer(modifier = Modifier.height(14.dp))

    Text(
        text = "وضعیت دوره مالی:",
        fontWeight = FontWeight.SemiBold,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(bottom = 6.dp)
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = periodStatus == "Open",
            onClick = { onPeriodStatusChange("Open") },
            label = { Text("دوره باز") },
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("settings_period_open")
        )
        FilterChip(
            selected = periodStatus == "Closed",
            onClick = { onPeriodStatusChange("Closed") },
            label = { Text("دوره بسته") },
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("settings_period_closed")
        )
    }
}

@Composable
internal fun BankingAndLateFeeSettingsTab(
    bankName: String,
    onBankNameChange: (String) -> Unit,
    accountHolder: String,
    onAccountHolderChange: (String) -> Unit,
    cardNumber: String,
    onCardNumberChange: (String) -> Unit,
    iban: String,
    onIbanChange: (String) -> Unit,
    dueDayText: String,
    onDueDayChange: (String) -> Unit,
    lateFeeEnabled: Boolean,
    onLateFeeEnabledChange: (Boolean) -> Unit,
    lateFeePercentText: String,
    onLateFeePercentChange: (String) -> Unit,
    graceDaysText: String,
    onGraceDaysChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "اطلاعات حساب بانکی و کپی سریع ساکنان",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "شماره کارت و شبای ثبت‌شده در بخش پرداخت ساکنان برای کپی سریع نمایش داده می‌شود.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OutlinedTextField(
            value = bankName,
            onValueChange = { onBankNameChange(it.take(60)) },
            label = { Text("نام بانک") },
            placeholder = { Text("مثال: بانک ملت / ملی / سامان") },
            leadingIcon = { Icon(Icons.Default.AccountBalance, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_bank_name")
        )

        OutlinedTextField(
            value = accountHolder,
            onValueChange = { onAccountHolderChange(it.take(80)) },
            label = { Text("نام صاحب حساب / صندوق") },
            placeholder = { Text("مثال: صندوق مجتمع P-Home") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_bank_holder_name")
        )

        OutlinedTextField(
            value = cardNumber,
            onValueChange = { onCardNumberChange(it.filter { ch -> ch.isDigit() }.take(16)) },
            label = { Text("شماره کارت ۱۶ رقمی") },
            placeholder = { Text("6104337700001234") },
            leadingIcon = { Icon(Icons.Default.CreditCard, contentDescription = null) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_bank_card_number")
        )

        OutlinedTextField(
            value = iban,
            onValueChange = { onIbanChange(it.uppercase().replace(" ", "").take(26)) },
            label = { Text("شماره شبا (IBAN)") },
            placeholder = { Text("IR000000000000000000000000") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_bank_iban")
        )

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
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
                    Text(
                        text = "مهلت پرداخت و جریمه دیرکرد ماهانه",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = lateFeeEnabled,
                        onCheckedChange = onLateFeeEnabledChange,
                        modifier = Modifier.testTag("settings_bank_late_fee_switch")
                    )
                }

                OutlinedTextField(
                    value = dueDayText,
                    onValueChange = { onDueDayChange(it.filter { ch -> ch.isDigit() }.take(2)) },
                    label = { Text("روز سررسید پرداخت در هر ماه (۱ تا ۲۹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_bank_due_day")
                )

                if (lateFeeEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = lateFeePercentText,
                            onValueChange = { input ->
                                onLateFeePercentChange(input.filter { it.isDigit() || it == '.' }.take(5))
                            },
                            label = { Text("درصد جریمه") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_bank_late_fee_percent")
                        )
                        OutlinedTextField(
                            value = graceDaysText,
                            onValueChange = { onGraceDaysChange(it.filter { ch -> ch.isDigit() }.take(2)) },
                            label = { Text("مهلت ارفاق (روز)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_bank_grace_days")
                        )
                    }
                    val targetDay = ((dueDayText.toIntOrNull() ?: 10).coerceIn(1, 29) + (graceDaysText.toIntOrNull() ?: 3).coerceIn(0, 15)).coerceAtMost(30)
                    Text(
                        text = "در صورت بدهکاری پس از روز ${PersianDateUtil.formatInt(targetDay)} هر ماه، جریمه در تب اتوماسیون آماده اعمال است.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
