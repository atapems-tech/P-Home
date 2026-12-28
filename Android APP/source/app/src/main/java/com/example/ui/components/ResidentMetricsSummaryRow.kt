package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.util.PersianDateUtil

@Composable
fun ResidentMetricsSummaryRow(
    totalApprovedPaid: Long,
    pendingCount: Int,
    totalCount: Int,
    formatCurrency: (Long) -> String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("payment_metrics_row"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ResidentMetricGlassTile(
            label = "پرداختی تأییدشده",
            value = formatCurrency(totalApprovedPaid),
            accent = StatusSuccess,
            valueColor = StatusSuccess,
            modifier = Modifier.weight(1.15f)
        )
        ResidentMetricGlassTile(
            label = "در انتظار تأیید",
            value = "${PersianDateUtil.formatInt(pendingCount)} فیش",
            accent = if (pendingCount > 0) StatusWarning else null,
            valueColor = if (pendingCount > 0) StatusWarning else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        ResidentMetricGlassTile(
            label = "کل فیش‌ها",
            value = "${PersianDateUtil.formatInt(totalCount)} تراکنش",
            accent = MaterialTheme.colorScheme.primary,
            valueColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ResidentMetricGlassTile(
    label: String,
    value: String,
    accent: Color?,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val animatedValueColor by animateColorAsState(
        targetValue = valueColor,
        animationSpec = tween(durationMillis = 260),
        label = "resident_metric_value_color"
    )
    LiquidGlassCard(
        shape = RoundedCornerShape(18.dp),
        tier = GlassTier.DENSE,
        accentTint = accent,
        elevation = 4.dp,
        pressScale = 0.965f,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            (accent ?: MaterialTheme.colorScheme.primary).copy(alpha = if (accent != null) 0.08f else 0.03f),
                            Color.Transparent
                        )
                    )
                )
                .padding(horizontal = 11.dp, vertical = 11.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            LiquidGlassAnimatedText(
                text = value,
                fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.bodyMedium,
                color = animatedValueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
