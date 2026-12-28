package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.BuildingEntity
import com.example.ui.components.GlassTier
import com.example.ui.components.LiquidGlassAnimatedText
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassStatusPulseDot
import com.example.ui.components.PHomeBrandIcon
import com.example.ui.components.glassInnerWell
import com.example.ui.components.liquidGlassShimmer
import com.example.ui.theme.LocalStatusColors
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.viewmodel.FinancialSummary
import com.example.util.PersianDateUtil

@Composable
fun ManagerHeroCard(
    building: BuildingEntity?,
    summary: FinancialSummary,
    formatCurrency: (Long) -> String
) {
    val statusColors = LocalStatusColors.current
    val balanceColor by animateColorAsState(
        targetValue = if (summary.totalBalance >= 0) StatusSuccess else StatusError,
        animationSpec = tween(durationMillis = 280),
        label = "manager_hero_balance_color"
    )

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("manager_hero_card"),
        shape = RoundedCornerShape(28.dp),
        tier = GlassTier.FLOATING,
        accentTint = MaterialTheme.colorScheme.primary,
        elevation = 12.dp,
        borderWidth = 1.2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassShimmer(shape = RoundedCornerShape(28.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            statusColors.managerHeroStart.copy(alpha = 0.28f),
                            statusColors.managerHeroEnd.copy(alpha = 0.14f)
                        )
                    )
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Row(
                        modifier = Modifier
                            .glassInnerWell(
                                shape = RoundedCornerShape(50),
                                accentTint = MaterialTheme.colorScheme.primary
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("manager_role_identity_badge"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        LiquidGlassStatusPulseDot(
                            color = MaterialTheme.colorScheme.primary,
                            isLive = true,
                            size = 6.dp
                        )
                        Icon(
                            imageVector = Icons.Default.AdminPanelSettings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = stringResource(R.string.role_badge_manager),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = building?.name?.ifBlank { "مدیریت ساختمان" } ?: "مدیریت ساختمان",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val mgrText = building?.managerName?.takeIf { it.isNotBlank() } ?: "ثبت‌نشده"
                    val unitsCount = PersianDateUtil.formatInt(building?.totalUnits ?: 0)
                    Text(
                        text = "مدیر: $mgrText • $unitsCount واحد",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                PHomeBrandIcon(
                    size = 54.dp,
                    shape = RoundedCornerShape(16.dp),
                    contentDescription = "P-Home",
                    borderWidth = 1.dp,
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                )
            }

            // Quiet single recessed financial summary well — zero competing borders
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassInnerWell(shape = RoundedCornerShape(18.dp))
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "مانده صندوق",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    LiquidGlassAnimatedText(
                        text = formatCurrency(summary.totalBalance),
                        fontWeight = FontWeight.ExtraBold,
                        color = balanceColor,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .width(1.dp)
                        .height(34.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                )

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "بدهی ساکنان",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    LiquidGlassAnimatedText(
                        text = formatCurrency(summary.totalOutstandingDebt),
                        fontWeight = FontWeight.ExtraBold,
                        color = StatusError,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun ManagerScannerQuickCard(onOpenScannerClick: () -> Unit) {
    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        tier = GlassTier.CARD,
        accentTint = MaterialTheme.colorScheme.primary,
        elevation = 6.dp,
        onClick = onOpenScannerClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("btn_open_manager_scanner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .glassInnerWell(
                        shape = RoundedCornerShape(14.dp),
                        accentTint = MaterialTheme.colorScheme.primary
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.QrCodeScanner,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "اسکنر اعتبارسنجی ورود",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "اسکن QR و تأیید ورود ساکنان و مهمانان",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = onOpenScannerClick,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("اسکن", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
}

@Composable
fun ManagerVisitorQuickCard(
    onVisitorLogsClick: () -> Unit,
    onGenerateVisitorPassClick: () -> Unit
) {
    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        tier = GlassTier.CARD,
        accentTint = MaterialTheme.colorScheme.secondary,
        elevation = 6.dp,
        onClick = onVisitorLogsClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_visitor_management_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .glassInnerWell(
                            shape = RoundedCornerShape(14.dp),
                            accentTint = MaterialTheme.colorScheme.secondary
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Groups,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "مدیریت تردد و مهمانان",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "کارت پارکینگ موقت و فهرست آفلاین ساکنان",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onGenerateVisitorPassClick,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_manager_generate_visitor_qr")
                ) {
                    Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("صدور QR", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                Button(
                    onClick = onVisitorLogsClick,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("گزارش تردد", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
