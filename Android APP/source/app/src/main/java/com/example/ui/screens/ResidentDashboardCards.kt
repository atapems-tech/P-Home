package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.BuildingEntity
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.UnitEntity
import com.example.ui.components.GlassTier
import com.example.ui.components.LiquidGlassAnimatedText
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassStatusPulseDot
import com.example.ui.components.glassInnerWell
import com.example.ui.components.liquidGlassShimmer
import com.example.ui.components.liquidGlassSurface
import com.example.ui.theme.LocalStatusColors
import com.example.ui.theme.OnStatusErrorContainer
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import com.example.util.PersianDateUtil

@Composable
fun ResidentOfflineWarningBanner() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = RoundedCornerShape(16.dp),
                tier = GlassTier.SUBTLE,
                accentTint = StatusError,
                borderWidth = 1.dp
            )
            .testTag("resident_offline_banner")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.CloudOff,
                contentDescription = null,
                tint = StatusError,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = "اتصال ابری موقتاً برقرار نیست (حالت آفلاین)",
                    fontWeight = FontWeight.Bold,
                    color = StatusError,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "اطلاعات نمایش‌داده‌شده بر اساس آخرین همگام‌سازی است. رسیدها و درخواست‌های جدید پس از اتصال مجدد اینترنت ارسال و بررسی می‌شوند.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
fun ResidentDuesHeroCard(
    building: BuildingEntity?,
    currentUnit: UnitEntity,
    formatCurrency: (Long) -> String,
    formatMonthlyCharge: (UnitEntity) -> String,
    onNewPaymentClick: () -> Unit,
    canPay: Boolean = true
) {
    val statusColors = LocalStatusColors.current
    val hasDebt = currentUnit.currentDebt > 0
    val accentColor by animateColorAsState(
        targetValue = if (hasDebt) StatusError else StatusSuccess,
        animationSpec = tween(durationMillis = 320),
        label = "resident_hero_accent"
    )
    val badgeBg by animateColorAsState(
        targetValue = if (hasDebt) StatusErrorContainer else StatusSuccessContainer,
        animationSpec = tween(durationMillis = 280),
        label = "resident_hero_badge_bg"
    )
    val badgeFg by animateColorAsState(
        targetValue = if (hasDebt) OnStatusErrorContainer else OnStatusSuccessContainer,
        animationSpec = tween(durationMillis = 280),
        label = "resident_hero_badge_fg"
    )

    LiquidGlassCard(
        shape = RoundedCornerShape(26.dp),
        tier = GlassTier.FLOATING,
        accentTint = accentColor,
        elevation = 10.dp,
        borderWidth = 1.2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("payment_dues_status_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassShimmer(shape = RoundedCornerShape(26.dp))
                .background(
                    Brush.verticalGradient(
                        if (hasDebt) {
                            listOf(statusColors.residentDueStart.copy(alpha = 0.28f), statusColors.residentDueEnd.copy(alpha = 0.16f))
                        } else {
                            listOf(statusColors.residentClearedStart.copy(alpha = 0.30f), statusColors.residentClearedEnd.copy(alpha = 0.18f))
                        }
                    )
                )
                .padding(18.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)),
                modifier = Modifier.testTag("resident_role_identity_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    LiquidGlassStatusPulseDot(
                        color = accentColor,
                        isLive = true,
                        size = 6.dp
                    )
                    Icon(
                        imageVector = Icons.Default.Home,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "${stringResource(R.string.role_badge_resident)} • واحد ${PersianDateUtil.formatInt(currentUnit.unitNumber)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Apartment,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "واحد ${PersianDateUtil.formatInt(currentUnit.unitNumber)} - ${currentUnit.residentName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${building?.name ?: "ساختمان"} | طبقه ${PersianDateUtil.formatInt(currentUnit.floorNumber)} (${PersianDateUtil.formatInt(currentUnit.areaSqm.toInt())} متر مربع)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = badgeBg.copy(alpha = 0.88f),
                    modifier = Modifier.testTag("dues_status_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (currentUnit.currentDebt > 0) Icons.Default.Warning else Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = badgeFg,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (currentUnit.currentDebt > 0) "بدهکار شارژ" else "شارژ تسویه",
                            color = badgeFg,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassInnerWell(shape = RoundedCornerShape(16.dp), accentTint = accentColor)
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (currentUnit.currentDebt > 0) "بدهی شارژ" else "مانده حساب",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    LiquidGlassAnimatedText(
                        text = if (currentUnit.currentDebt == 0L) "۰ تومان" else formatCurrency(kotlin.math.abs(currentUnit.currentDebt)),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text(
                        text = "شارژ ماه جاری",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    LiquidGlassAnimatedText(
                        text = formatMonthlyCharge(currentUnit),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassInnerWell(shape = RoundedCornerShape(12.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (currentUnit.currentDebt > 0) {
                            "مهلت پرداخت تا پنجم ماه است؛ پس از واریز، فیش را ثبت کنید."
                        } else {
                            "شارژ این دوره پرداخت شده و حساب شما تسویه است."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = onNewPaymentClick,
                enabled = canPay,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_pay_monthly_dues"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Payment,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (canPay) "ثبت واریز شارژ (کارت‌به‌کارت)" else "در انتظار تأیید مدیر",
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun ResidentPersonalQrPassCard(onShowResidentQrClick: () -> Unit) {
    LiquidGlassCard(
        shape = RoundedCornerShape(20.dp),
        tier = GlassTier.CARD,
        accentTint = MaterialTheme.colorScheme.primary,
        elevation = 6.dp,
        pressScale = 0.965f,
        onClick = onShowResidentQrClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("btn_show_resident_qr")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .glassInnerWell(shape = RoundedCornerShape(12.dp), accentTint = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(
                        imageVector = Icons.Default.QrCode,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "کد QR اختصاصی تردد",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "ارائه به نگهبانی و احراز هویت سریع",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Button(
                onClick = onShowResidentQrClick,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("نمایش", fontSize = 12.sp, maxLines = 1)
            }
        }
    }
}

@Composable
fun ResidentRecentPaymentItemCard(
    payment: PaymentReceiptEntity,
    formatCurrency: (Long) -> String
) {
    val isApproved = payment.status.equals("APPROVED", true)
    val isPending = payment.status.contains("PENDING", true)
    val badgeBg = when {
        isApproved -> StatusSuccessContainer
        isPending -> StatusWarningContainer
        else -> StatusErrorContainer
    }
    val badgeFg = when {
        isApproved -> OnStatusSuccessContainer
        isPending -> OnStatusWarningContainer
        else -> OnStatusErrorContainer
    }

    LiquidGlassCard(
        shape = RoundedCornerShape(18.dp),
        tier = GlassTier.DENSE,
        elevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("payment_item_card_${payment.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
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
                    Icon(
                        imageVector = Icons.Default.Receipt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "واریز شارژ واحد ${PersianDateUtil.formatInt(payment.unitNumber)}",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeBg.copy(alpha = 0.88f),
                    modifier = Modifier.testTag("payment_status_badge_${payment.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = when {
                                isApproved -> Icons.Default.CheckCircle
                                isPending -> Icons.Default.HourglassTop
                                else -> Icons.Default.Cancel
                            },
                            contentDescription = null,
                            tint = badgeFg,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = when {
                                isApproved -> "تأییدشده"
                                isPending -> "در بررسی"
                                else -> "ردشده"
                            },
                            color = badgeFg,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "پیگیری: ${PersianDateUtil.toPersianDigits(payment.trackingNumber)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formatCurrency(payment.amount),
                    fontWeight = FontWeight.Bold,
                    color = StatusSuccess,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "تاریخ: ${PersianDateUtil.toPersianDigits(payment.paymentDate)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (payment.paymentMethod.isNotBlank()) {
                    Text(
                        text = if (payment.paymentMethod == "CARD_TO_CARD") "کارت‌به‌کارت" else payment.paymentMethod,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (payment.note.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "یادداشت: ${payment.note}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
