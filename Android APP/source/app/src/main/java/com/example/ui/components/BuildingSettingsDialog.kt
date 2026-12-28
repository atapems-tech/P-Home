package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.BuildingEntity
import com.example.data.model.ChargeRuleEntity
import com.example.data.model.FinancialPeriodEntity
import com.example.data.security.BuildingFinancePolicy

@Composable
fun BuildingSettingsDialog(
    building: BuildingEntity?,
    chargeRule: ChargeRuleEntity?,
    currentPeriod: FinancialPeriodEntity?,
    onSaveSettings: (
        name: String,
        address: String,
        totalUnits: Int,
        totalAreaSqm: Double,
        managerPhone: String,
        rules: String,
        calculationFormula: String,
        baseAmount: Long,
        ratePerSqm: Long,
        ratePerPerson: Long,
        billingCycle: String
    ) -> Unit,
    onSaveFinancialPeriod: (periodName: String, startDate: String, endDate: String, status: String) -> Unit,
    onDismiss: () -> Unit,
    financePolicy: BuildingFinancePolicy? = null,
    onSaveFinancePolicy: ((BuildingFinancePolicy) -> Unit)? = null,
    initialTab: Int = 0
) {
    val clipboardManager = LocalClipboardManager.current
    val maxTab = if (onSaveFinancePolicy != null || financePolicy != null) 3 else 2
    var selectedTab by remember(initialTab) { mutableStateOf(initialTab.coerceIn(0, maxTab)) }

    var name by remember(building) { mutableStateOf(building?.name ?: "") }
    var address by remember(building) { mutableStateOf(building?.address ?: "") }
    var totalUnitsText by remember(building) { mutableStateOf(building?.totalUnits?.takeIf { it > 0 }?.toString() ?: "") }
    var totalAreaText by remember(building) { mutableStateOf(building?.totalAreaSqm?.takeIf { it > 0.0 }?.toString() ?: "") }
    var managerPhone by remember(building) { mutableStateOf(building?.managerPhone ?: "") }
    var rules by remember(building) { mutableStateOf(building?.rules ?: "") }

    var calculationFormula by remember(chargeRule, building) {
        mutableStateOf(chargeRule?.calculationFormula ?: building?.chargeCalculationType ?: "BY_AREA")
    }
    var baseAmountText by remember(chargeRule, building) {
        mutableStateOf((chargeRule?.baseAmount ?: building?.baseCharge)?.takeIf { it > 0L }?.toString() ?: "")
    }
    var ratePerSqmText by remember(chargeRule, building) {
        mutableStateOf((chargeRule?.ratePerSqm ?: building?.ratePerSqm)?.takeIf { it > 0L }?.toString() ?: "")
    }
    var ratePerPersonText by remember(chargeRule, building) {
        mutableStateOf((chargeRule?.ratePerPerson ?: building?.ratePerPerson)?.takeIf { it > 0L }?.toString() ?: "")
    }
    var billingCycle by remember(chargeRule) {
        mutableStateOf(chargeRule?.billingCycle ?: "ماهانه")
    }

    var periodName by remember(currentPeriod) { mutableStateOf(currentPeriod?.periodName ?: "") }
    var periodStartDate by remember(currentPeriod) { mutableStateOf(currentPeriod?.startDate ?: "") }
    var periodEndDate by remember(currentPeriod) { mutableStateOf(currentPeriod?.endDate ?: "") }
    var periodStatus by remember(currentPeriod) { mutableStateOf(currentPeriod?.status ?: "Open") }

    val initialPolicy = financePolicy ?: BuildingFinancePolicy()
    var bankName by remember(financePolicy) { mutableStateOf(initialPolicy.bankName) }
    var accountHolder by remember(financePolicy) { mutableStateOf(initialPolicy.accountHolderName) }
    var cardNumber by remember(financePolicy) { mutableStateOf(initialPolicy.cardNumber) }
    var iban by remember(financePolicy) { mutableStateOf(initialPolicy.iban) }
    var dueDayText by remember(financePolicy) { mutableStateOf(initialPolicy.paymentDueDayOfMonth.toString()) }
    var lateFeeEnabled by remember(financePolicy) { mutableStateOf(initialPolicy.lateFeeEnabled) }
    var lateFeePercentText by remember(financePolicy) { mutableStateOf(initialPolicy.lateFeePercent.toString()) }
    var graceDaysText by remember(financePolicy) { mutableStateOf(initialPolicy.lateFeeGraceDays.toString()) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .padding(vertical = 20.dp)
                .testTag("building_settings_dialog"),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "تنظیمات و قواعد ساختمان",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "مشخصات، فرمول شارژ، دوره مالی و تنظیمات بانکی",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "بستن")
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                ScrollableTabRow(
                    selectedTabIndex = selectedTab,
                    edgePadding = 4.dp,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.clip(RoundedCornerShape(12.dp))
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("مشخصات", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1) },
                        modifier = Modifier.testTag("settings_tab_general")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("فرمول شارژ", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1) },
                        modifier = Modifier.testTag("settings_tab_charge")
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("دوره مالی", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1) },
                        modifier = Modifier.testTag("settings_tab_period")
                    )
                    if (onSaveFinancePolicy != null || financePolicy != null) {
                        Tab(
                            selected = selectedTab == 3,
                            onClick = { selectedTab = 3 },
                            text = { Text("بانک و جریمه", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1) },
                            modifier = Modifier.testTag("settings_tab_bank")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    when (selectedTab) {
                        0 -> GeneralBuildingSettingsTab(
                            name = name,
                            onNameChange = { name = it },
                            address = address,
                            onAddressChange = { address = it },
                            totalUnitsText = totalUnitsText,
                            onTotalUnitsChange = { totalUnitsText = it },
                            totalAreaText = totalAreaText,
                            onTotalAreaChange = { totalAreaText = it },
                            managerPhone = managerPhone,
                            onManagerPhoneChange = { managerPhone = it },
                            rules = rules,
                            onRulesChange = { rules = it },
                            relaySyncToken = building?.relaySyncToken.orEmpty(),
                            onCopyRelayToken = {
                                val tok = building?.relaySyncToken.orEmpty()
                                if (tok.isNotBlank()) clipboardManager.setText(AnnotatedString(tok))
                            }
                        )
                        1 -> ChargeRulesSettingsTab(
                            calculationFormula = calculationFormula,
                            onFormulaChange = { calculationFormula = it },
                            baseAmountText = baseAmountText,
                            onBaseAmountChange = { baseAmountText = it },
                            ratePerSqmText = ratePerSqmText,
                            onRatePerSqmChange = { ratePerSqmText = it },
                            ratePerPersonText = ratePerPersonText,
                            onRatePerPersonChange = { ratePerPersonText = it },
                            billingCycle = billingCycle,
                            onBillingCycleChange = { billingCycle = it }
                        )
                        2 -> FinancialPeriodSettingsTab(
                            periodName = periodName,
                            onPeriodNameChange = { periodName = it },
                            periodStartDate = periodStartDate,
                            onPeriodStartDateChange = { periodStartDate = it },
                            periodEndDate = periodEndDate,
                            onPeriodEndDateChange = { periodEndDate = it },
                            periodStatus = periodStatus,
                            onPeriodStatusChange = { periodStatus = it }
                        )
                        3 -> BankingAndLateFeeSettingsTab(
                            bankName = bankName,
                            onBankNameChange = { bankName = it },
                            accountHolder = accountHolder,
                            onAccountHolderChange = { accountHolder = it },
                            cardNumber = cardNumber,
                            onCardNumberChange = { cardNumber = it },
                            iban = iban,
                            onIbanChange = { iban = it },
                            dueDayText = dueDayText,
                            onDueDayChange = { dueDayText = it },
                            lateFeeEnabled = lateFeeEnabled,
                            onLateFeeEnabledChange = { lateFeeEnabled = it },
                            lateFeePercentText = lateFeePercentText,
                            onLateFeePercentChange = { lateFeePercentText = it },
                            graceDaysText = graceDaysText,
                            onGraceDaysChange = { graceDaysText = it }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(14.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("انصراف")
                    }

                    Button(
                        onClick = {
                            onSaveSettings(
                                name.trim(),
                                address.trim(),
                                totalUnitsText.toIntOrNull() ?: 1,
                                totalAreaText.toDoubleOrNull() ?: 0.0,
                                managerPhone.trim(),
                                rules.trim(),
                                calculationFormula,
                                baseAmountText.toLongOrNull() ?: 0L,
                                ratePerSqmText.toLongOrNull() ?: 0L,
                                ratePerPersonText.toLongOrNull() ?: 0L,
                                billingCycle
                            )
                            val periodChanged = periodName.trim() != (currentPeriod?.periodName ?: "").trim() ||
                                periodStartDate.trim() != (currentPeriod?.startDate ?: "").trim() ||
                                periodEndDate.trim() != (currentPeriod?.endDate ?: "").trim() ||
                                periodStatus != (currentPeriod?.status ?: "Open")
                            if (periodName.isNotBlank() && (selectedTab == 2 || periodChanged)) {
                                onSaveFinancialPeriod(periodName.trim(), periodStartDate.trim(), periodEndDate.trim(), periodStatus)
                            }
                            if (onSaveFinancePolicy != null) {
                                val updatedPolicy = BuildingFinancePolicy(
                                    bankName = bankName.trim(),
                                    accountHolderName = accountHolder.trim(),
                                    cardNumber = cardNumber.filter { it.isDigit() }.take(16),
                                    iban = iban.trim().uppercase(),
                                    paymentDueDayOfMonth = (dueDayText.toIntOrNull() ?: 10).coerceIn(1, 29),
                                    lateFeeEnabled = lateFeeEnabled,
                                    lateFeePercent = (lateFeePercentText.toDoubleOrNull() ?: 2.0).coerceIn(0.0, 25.0),
                                    lateFeeGraceDays = (graceDaysText.toIntOrNull() ?: 3).coerceIn(0, 15)
                                )
                                if (updatedPolicy != initialPolicy || selectedTab == 3) {
                                    onSaveFinancePolicy(updatedPolicy)
                                }
                            }
                            onDismiss()
                        },
                        modifier = Modifier.weight(1.5f).heightIn(min = 48.dp).testTag("save_building_settings_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ذخیره تنظیمات", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
