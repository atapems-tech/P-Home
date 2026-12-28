package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.UnitEntity
import com.example.data.repository.ReserveFundSettings
import com.example.data.security.BuildingFinancePolicy
import com.example.ui.components.LocalFloatingChromeInsets
import com.example.ui.components.PendingResidentApprovalBanner
import com.example.ui.components.ReserveFundBreakdownCard
import com.example.ui.components.ResidentOverdueReminderBanner
import com.example.ui.components.isMembershipRestricted
import com.example.ui.components.liquidCardEntrance
import com.example.util.OverdueExpenseHighlight
import com.example.util.PersianDateUtil

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResidentPaymentsScreen(
    payments: List<PaymentReceiptEntity>,
    onNewPaymentClick: () -> Unit,
    formatCurrency: (Long) -> String,
    modifier: Modifier = Modifier,
    currentUnit: UnitEntity? = null,
    monthlyChargeAmount: Long = 0L,
    financePolicy: BuildingFinancePolicy? = null,
    onCopiedFeedback: (String) -> Unit = {},
    onOpenUnitStatement: (() -> Unit)? = null,
    reserveFund: ReserveFundSettings? = null,
    totalBuildingBalance: Long = 0L,
    overdueExpenseHighlights: List<OverdueExpenseHighlight> = emptyList(),
    showOverdueReminderBanner: Boolean = false,
    overdueReminderLateFee: Long = 0L,
    overdueReminderDays: Int = 0
) {
    val isRestricted = currentUnit.isMembershipRestricted()
    var paymentFilter by remember { mutableStateOf("ALL") }
    var overdueBannerDismissed by remember(currentUnit?.id) { mutableStateOf(false) }

    val filteredPayments = remember(payments, paymentFilter) {
        when (paymentFilter) {
            "PENDING" -> payments.filter { it.status.uppercase().contains("PENDING") }
            "APPROVED" -> payments.filter { it.status.uppercase().contains("APPROV") }
            "REJECTED" -> payments.filter { it.status.uppercase().contains("REJECT") }
            else -> payments
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .testTag("resident_payments_list"),
            contentPadding = PaddingValues(top = 12.dp, bottom = (28.dp + LocalFloatingChromeInsets.current.bottomPadding).coerceAtLeast(88.dp)),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (currentUnit != null && isRestricted) {
                item {
                    PendingResidentApprovalBanner(unit = currentUnit)
                }
            }

            if (currentUnit != null && showOverdueReminderBanner && !overdueBannerDismissed && currentUnit.currentDebt > 0L) {
                item {
                    ResidentOverdueReminderBanner(
                        unitNumber = currentUnit.unitNumber,
                        baseDebt = currentUnit.currentDebt,
                        lateFee = overdueReminderLateFee,
                        daysOverdue = overdueReminderDays,
                        expenseHighlights = overdueExpenseHighlights,
                        policy = financePolicy,
                        formatCurrency = formatCurrency,
                        onPayNowClick = onNewPaymentClick,
                        onDismiss = { overdueBannerDismissed = true },
                        canPay = !isRestricted
                    )
                }
            }

            if (currentUnit != null) {
                item {
                    ResidentMonthlyChargeTrackerCard(
                        unit = currentUnit,
                        monthlyChargeAmount = monthlyChargeAmount,
                        payments = payments,
                        formatCurrency = formatCurrency,
                        onSubmitBankReceiptClick = onNewPaymentClick,
                        isRestricted = isRestricted,
                        financePolicy = financePolicy,
                        onCopiedFeedback = onCopiedFeedback
                    )
                }
                if (onOpenUnitStatement != null) {
                    item {
                        OutlinedButton(
                            onClick = onOpenUnitStatement,
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .liquidCardEntrance(index = 1)
                                .testTag("btn_resident_open_unit_statement")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "صورت‌حساب ماهانه و اشتراک (PDF / متن)",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (reserveFund != null) {
                    item {
                        ReserveFundBreakdownCard(
                            totalBalance = totalBuildingBalance,
                            settings = reserveFund,
                            formatCurrency = formatCurrency,
                            isManager = false
                        )
                    }
                }
            }

            item {
                Text(
                    text = "سوابق پرداخت و رسیدهای بانکی این واحد",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            item {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = paymentFilter == "ALL",
                        onClick = { paymentFilter = "ALL" },
                        label = { Text("همه (${PersianDateUtil.formatInt(payments.size)})") },
                        modifier = Modifier.testTag("resident_filter_payments_all")
                    )
                    FilterChip(
                        selected = paymentFilter == "PENDING",
                        onClick = { paymentFilter = "PENDING" },
                        label = { Text("در انتظار") },
                        modifier = Modifier.testTag("resident_filter_payments_pending")
                    )
                    FilterChip(
                        selected = paymentFilter == "APPROVED",
                        onClick = { paymentFilter = "APPROVED" },
                        label = { Text("تأیید شده") },
                        modifier = Modifier.testTag("resident_filter_payments_approved")
                    )
                    FilterChip(
                        selected = paymentFilter == "REJECTED",
                        onClick = { paymentFilter = "REJECTED" },
                        label = { Text("رد شده") },
                        modifier = Modifier.testTag("resident_filter_payments_rejected")
                    )
                }
            }

            if (filteredPayments.isEmpty()) {
                item {
                    Text(
                        text = if (isRestricted) {
                            "پس از تأیید عضویت توسط مدیر ساختمان می‌توانید رسید بانکی واریز شارژ ثبت کنید."
                        } else if (payments.isEmpty()) {
                            "تاکنون پرداختی ثبت نشده است. با دکمه «ثبت رسید بانکی جدید» می‌توانید فیش واریزی خود را ثبت کنید."
                        } else {
                            "رسید بانکی با این وضعیت یافت نشد."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
            } else {
                items(filteredPayments, key = { it.id }) { payment ->
                    PaymentReceiptItemCard(
                        payment = payment,
                        formatCurrency = formatCurrency,
                        onApprove = {},
                        onReview = {},
                        showManagerActions = false
                    )
                }
            }
        }

        if (!isRestricted) {
            FloatingActionButton(
                onClick = onNewPaymentClick,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = (LocalFloatingChromeInsets.current.bottomPadding + 12.dp).coerceAtLeast(24.dp), end = 20.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("fab_resident_new_payment")
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "ثبت رسید بانکی جدید")
            }
        }
    }
}
