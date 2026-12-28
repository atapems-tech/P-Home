package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.security.DataAccessPolicyEngine.RegistrationFeeStatus
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import com.example.util.PersianDateUtil

/**
 * کارت مینیمال وضعیت هزینه ثبت‌نام اولیه و راهنمای بازگشایی دسترسی‌ها در صفحه اصلی ساکن
 */
@Composable
fun ResidentRegistrationStatusCard(
    modifier: Modifier = Modifier
) {
    val governance = LocalDataGovernanceContext.current
    val policy = governance.policy
    if (!policy.requireRegistrationFeeForOffers && !policy.requireRegistrationFeeForTechPhone) {
        return
    }
    val status = governance.registrationFeeStatus()
    when (status) {
        RegistrationFeeStatus.APPROVED -> {
            LiquidGlassCard(
                shape = RoundedCornerShape(16.dp),
                tier = GlassTier.SUBTLE,
                accentTint = StatusSuccess,
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("resident_registration_status_approved_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .glassInnerWell(RoundedCornerShape(10.dp), accentTint = StatusSuccess),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "ثبت‌نام تأیید شده",
                            tint = StatusSuccess,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "ثبت‌نام اولیه تأیید شده",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "دسترسی به کدهای تخفیف باز است • تماس پس از ثبت سفارش فعال می‌شود",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = StatusSuccessContainer
                    ) {
                        Text(
                            text = "فعال",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = OnStatusSuccessContainer,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        RegistrationFeeStatus.PENDING_REVIEW -> {
            LiquidGlassCard(
                shape = RoundedCornerShape(18.dp),
                tier = GlassTier.CARD,
                accentTint = MaterialTheme.colorScheme.primary,
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("resident_registration_status_pending_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .glassInnerWell(
                                RoundedCornerShape(12.dp),
                                accentTint = MaterialTheme.colorScheme.primary
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.HourglassTop,
                            contentDescription = "در انتظار تأیید مدیر",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "فیش ثبت‌نام در انتظار تأیید مدیر",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "بلافاصله پس از تأیید، تعرفه‌ها و کدهای تخفیف برای واحد شما باز می‌شوند.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        RegistrationFeeStatus.UNPAID -> {
            val interaction = remember { MutableInteractionSource() }
            LiquidGlassCard(
                shape = RoundedCornerShape(20.dp),
                tier = GlassTier.DENSE,
                accentTint = StatusWarning,
                elevation = 3.dp,
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("resident_registration_status_unpaid_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .glassInnerWell(RoundedCornerShape(12.dp), accentTint = StatusWarning),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.LockOpen,
                                contentDescription = "راهنمای بازگشایی دسترسی",
                                tint = StatusWarning,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "تکمیل ثبت‌نام اولیه واحد",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "مبلغ: ${PersianDateUtil.formatCurrencyToman(policy.registrationFeeAmount)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = OnStatusWarningContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = StatusWarningContainer,
                            border = BorderStroke(0.8.dp, StatusWarning.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = "محدود",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = OnStatusWarningContainer,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = "با پرداخت یک‌باره هزینه ثبت‌نام اولیه، کد تخفیف و تعرفه پیشنهادها باز می‌شود و پس از ثبت سفارش تعمیر فعال، شماره مستقیم تکنسین نیز قابل مشاهده است.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )

                    Button(
                        onClick = governance.onPayRegistrationFee,
                        interactionSource = interaction,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StatusWarning,
                            contentColor = MaterialTheme.colorScheme.surface
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .pressScaleFeedback(interaction)
                            .testTag("btn_home_pay_registration_fee")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Payments,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "پرداخت ثبت‌نام اولیه",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
