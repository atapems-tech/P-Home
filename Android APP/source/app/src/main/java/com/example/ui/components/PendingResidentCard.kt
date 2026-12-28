package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.UnitEntity
import com.example.ui.theme.OnStatusErrorContainer
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer

fun UnitEntity?.isPendingApproval(): Boolean =
    this != null && membershipStatus.equals("Pending", ignoreCase = true)

fun UnitEntity?.isSuspendedMembership(): Boolean =
    this != null && membershipStatus.equals("Suspended", ignoreCase = true)

fun UnitEntity?.isMembershipRestricted(): Boolean =
    isPendingApproval() || isSuspendedMembership()

@Composable
fun PendingResidentApprovalBanner(
    unit: UnitEntity,
    modifier: Modifier = Modifier
) {
    val isSuspended = unit.isSuspendedMembership()
    val containerColor = if (isSuspended) StatusErrorContainer.copy(alpha = 0.7f) else StatusWarningContainer.copy(alpha = 0.75f)
    val contentColor = if (isSuspended) OnStatusErrorContainer else OnStatusWarningContainer
    val borderColor = if (isSuspended) StatusError.copy(alpha = 0.45f) else StatusWarning.copy(alpha = 0.45f)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .testTag("pending_resident_approval_banner")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (isSuspended) Icons.Default.Block else Icons.Default.HourglassTop,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(22.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (isSuspended) {
                        stringResource(R.string.resident_suspended_title)
                    } else {
                        stringResource(R.string.resident_pending_approval_title)
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
                Text(
                    text = if (isSuspended) {
                        "حساب واحد ${unit.unitNumber} توسط مدیر معلق شده است و امکان ثبت فیش، گزارش خرابی یا صدور مجوز مهمان غیرفعال است."
                    } else {
                        "عضویت شما برای واحد ${unit.unitNumber} ثبت شده و در انتظار تأیید مدیر است. تا زمان تأیید، امکان ثبت فیش پرداختی، گزارش خرابی، سفارش تعمیر و مجوز مهمان غیرفعال است."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor
                )
            }
        }
    }
}
