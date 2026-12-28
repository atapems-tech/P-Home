package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import com.example.ui.components.MoneyAmountTextField
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.IranProvinceCitySelector
import com.example.ui.components.ManualGpsCoordinateEditor
import com.example.util.DeviceGeoPoint

@Composable
internal fun BuildingSpecsContent(
    buildingId: String,
    buildingName: String,
    onBuildingNameChange: (String) -> Unit,
    managerName: String,
    onManagerNameChange: (String) -> Unit,
    managerPhone: String,
    onManagerPhoneChange: (String) -> Unit,
    address: String,
    onAddressChange: (String) -> Unit,
    totalUnits: String,
    onTotalUnitsChange: (String) -> Unit,
    totalFloors: String,
    onTotalFloorsChange: (String) -> Unit,
    totalAreaSqm: String,
    onTotalAreaSqmChange: (String) -> Unit,
    rules: String,
    onRulesChange: (String) -> Unit,
    calculationFormula: String,
    onCalculationFormulaChange: (String) -> Unit,
    baseAmount: String,
    onBaseAmountChange: (String) -> Unit,
    ratePerSqm: String,
    onRatePerSqmChange: (String) -> Unit,
    ratePerPerson: String,
    onRatePerPersonChange: (String) -> Unit,
    billingCycle: String,
    onBillingCycleChange: (String) -> Unit,
    latitude: Double = 35.7575,
    longitude: Double = 51.4380,
    isFetchingGps: Boolean = false,
    lastCapturedGpsPoint: DeviceGeoPoint? = null,
    isLocationServicesDisabled: Boolean = false,
    onCoordinatesChange: (Double, Double) -> Unit = { _, _ -> },
    onCaptureGps: () -> Unit = {},
    onReopenInitialSetup: () -> Unit = {},
    onOpenPeriodSettings: (() -> Unit)? = null,
    onOpenBankSettings: (() -> Unit)? = null,
    onSave: () -> Unit,
    onCopyBuildingId: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            com.example.ui.components.LiquidGlassCard(
                shape = RoundedCornerShape(22.dp),
                tier = com.example.ui.components.GlassTier.CARD,
                accentTint = MaterialTheme.colorScheme.primary,
                elevation = 5.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "شناسه یکتای ساختمان",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onCopyBuildingId,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("btn_copy_mgmt_bld_id")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("کپی", fontSize = 12.sp, maxLines = 1)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = buildingId,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }

                    Text(
                        text = "این شناسه یکتا در تمام کدهای QR تولیدشده برای ساکنان رمزگذاری می‌شود تا از ورود افراد متفرقه به مجتمع جلوگیری شود.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            com.example.ui.components.LiquidGlassCard(
                shape = RoundedCornerShape(22.dp),
                tier = com.example.ui.components.GlassTier.CARD,
                elevation = 5.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "مشخصات هویتی و ثبتی مجتمع",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )

                    OutlinedTextField(
                        value = buildingName,
                        onValueChange = onBuildingNameChange,
                        label = { Text("نام مجتمع مسکونی") },
                        leadingIcon = { Icon(Icons.Default.Apartment, contentDescription = null) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_mgmt_building_name"),
                        singleLine = true
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = managerName,
                            onValueChange = onManagerNameChange,
                            label = { Text("نام مدیر ساختمان") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_mgmt_manager_name"),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = managerPhone,
                            onValueChange = onManagerPhoneChange,
                            label = { Text("شماره تماس مدیر") },
                            leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_mgmt_manager_phone"),
                            singleLine = true
                        )
                    }

                    IranProvinceCitySelector(
                        address = address,
                        onAddressChange = onAddressChange,
                        latitude = latitude,
                        longitude = longitude,
                        onCityCoordinatesSuggested = onCoordinatesChange,
                        testTagPrefix = "mgmt"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = totalUnits,
                            onValueChange = onTotalUnitsChange,
                            label = { Text("تعداد واحدها") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_mgmt_total_units"),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = totalFloors,
                            onValueChange = onTotalFloorsChange,
                            label = { Text("تعداد طبقات") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_mgmt_total_floors"),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = totalAreaSqm,
                            onValueChange = onTotalAreaSqmChange,
                            label = { Text("متراژ کل (مترمربع)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_mgmt_total_area"),
                            singleLine = true
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ManualGpsCoordinateEditor(
                            latitude = latitude,
                            longitude = longitude,
                            isFetchingGps = isFetchingGps,
                            lastCapturedPoint = lastCapturedGpsPoint,
                            isLocationServicesDisabled = isLocationServicesDisabled,
                            onCoordinatesChange = onCoordinatesChange,
                            onCaptureGps = onCaptureGps,
                            testTagPrefix = "mgmt",
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        item {
            com.example.ui.components.LiquidGlassCard(
                shape = RoundedCornerShape(22.dp),
                tier = com.example.ui.components.GlassTier.CARD,
                elevation = 5.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Calculate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "فرمول و قواعد محاسبه شارژ",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = "نحوه محاسبه شارژ ماهانه واحدها:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                    androidx.compose.foundation.layout.FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "BY_AREA" to "متراژی" to "chip_formula_area",
                            "FIXED" to "ثابت" to "chip_formula_fixed",
                            "BY_PERSON_COUNT" to "نفری" to "chip_formula_person",
                            "COMPOSITE" to "ترکیبی" to "chip_formula_composite"
                        ).forEach { (pair, tag) ->
                            val (key, label) = pair
                            FilterChip(
                                selected = calculationFormula == key,
                                onClick = { onCalculationFormulaChange(key) },
                                label = { Text(label, maxLines = 1) },
                                leadingIcon = if (calculationFormula == key) {
                                    { Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                modifier = Modifier.testTag(tag)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MoneyAmountTextField(
                            value = baseAmount,
                            onValueChange = onBaseAmountChange,
                            label = { Text("شارژ پایه (تومان)") },
                            modifier = Modifier.testTag("input_mgmt_base_charge")
                        )

                        if (calculationFormula == "BY_AREA" || calculationFormula == "COMPOSITE") {
                            MoneyAmountTextField(
                                value = ratePerSqm,
                                onValueChange = onRatePerSqmChange,
                                label = { Text("نرخ هر متر (تومان)") },
                                modifier = Modifier.testTag("input_mgmt_rate_sqm")
                            )
                        }

                        if (calculationFormula == "BY_PERSON_COUNT" || calculationFormula == "COMPOSITE") {
                            MoneyAmountTextField(
                                value = ratePerPerson,
                                onValueChange = onRatePerPersonChange,
                                label = { Text("نرخ هر نفر (تومان)") },
                                modifier = Modifier.testTag("input_mgmt_rate_person")
                            )
                        }
                    }

                    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                    androidx.compose.foundation.layout.FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "دوره صدور شارژ:",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        listOf("ماهانه", "فصلی", "سالانه").forEach { cycle ->
                            FilterChip(
                                selected = billingCycle == cycle,
                                onClick = { onBillingCycleChange(cycle) },
                                label = { Text(cycle, maxLines = 1) },
                                modifier = Modifier.testTag("chip_cycle_$cycle")
                            )
                        }
                    }
                }
            }
        }

        item {
            com.example.ui.components.LiquidGlassCard(
                shape = RoundedCornerShape(22.dp),
                tier = com.example.ui.components.GlassTier.CARD,
                elevation = 5.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Gavel, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "قوانین و مقررات مشاعات",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    OutlinedTextField(
                        value = rules,
                        onValueChange = onRulesChange,
                        label = { Text("آیین‌نامه ساختمان (نمایش در بخش قوانین ساکنان)") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_mgmt_building_rules"),
                        minLines = 3
                    )
                }
            }
        }

        if (onOpenPeriodSettings != null || onOpenBankSettings != null) {
            item {
                com.example.ui.components.LiquidGlassCard(
                    shape = RoundedCornerShape(22.dp),
                    tier = com.example.ui.components.GlassTier.CARD,
                    elevation = 5.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mgmt_finance_settings_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.AccountBalance, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "تنظیمات دوره مالی و حساب بانکی",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = "مدیریت دوره مالی جاری، شماره کارت و شبا، روز سررسید و جریمه دیرکرد از اینجا انجام می‌شود.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (onOpenPeriodSettings != null) {
                                OutlinedButton(
                                    onClick = onOpenPeriodSettings,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("mgmt_open_period_settings_button")
                                ) {
                                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("دوره مالی", fontWeight = FontWeight.SemiBold)
                                }
                            }
                            if (onOpenBankSettings != null) {
                                OutlinedButton(
                                    onClick = onOpenBankSettings,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("mgmt_open_bank_settings_button")
                                ) {
                                    Icon(Icons.Default.AccountBalance, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("بانک و جریمه", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onSave,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("btn_save_building_management"),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "ثبت و ذخیره مشخصات ساختمان",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
                OutlinedButton(
                    onClick = onReopenInitialSetup,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_reopen_initial_setup")
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("تکرار فرم راه‌اندازی اولیه ساختمان", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
