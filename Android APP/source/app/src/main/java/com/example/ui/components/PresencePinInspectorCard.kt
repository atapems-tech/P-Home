package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.HomeRepairService
import androidx.compose.material.icons.filled.LocalOffer
import com.example.data.model.ServiceOfferEntity
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.viewmodel.PresencePin
import com.example.ui.viewmodel.PresencePinCategory
import com.example.util.DeviceGeoPoint
import com.example.util.DeviceLocationTracker

@Composable
fun MapMetricChip(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = color,
                maxLines = 1
            )
        }
    }
}

@Composable
fun PresencePinInspectorCard(
    pin: PresencePin,
    deviceLocation: DeviceGeoPoint?,
    onRecordVisitorExit: (String) -> Unit,
    onOpenOrderById: ((String) -> Unit)?,
    serviceOffers: List<ServiceOfferEntity> = emptyList(),
    onBookOfferClick: ((ServiceOfferEntity) -> Unit)? = null,
    formatCurrency: (Long) -> String = { "%,d تومان".format(it) }
) {
    val accent = pinAccentColor(pin.category)
    val linkedOffers = serviceOffers.filter { it.id in pin.linkedOfferIds && it.isAvailable() }
    var showNavChooser by remember(pin.id) { mutableStateOf(false) }
    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        tier = GlassTier.DENSE,
        accentTint = accent,
        elevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("presence_pin_inspector_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = when (pin.category) {
                            PresencePinCategory.VISITOR_INSIDE -> Icons.Default.Person
                            PresencePinCategory.BUILDING_ANCHOR -> Icons.Default.Apartment
                            PresencePinCategory.MY_GPS -> Icons.Default.MyLocation
                            PresencePinCategory.ACTIVE_SERVICE_HOME -> Icons.Default.HomeRepairService
                            else -> Icons.Default.Engineering
                        },
                        contentDescription = null,
                        tint = accent
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            pin.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                        Text(
                            pin.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(shape = RoundedCornerShape(10.dp), color = accent.copy(alpha = 0.14f)) {
                    Text(
                        text = pin.badgeText,
                        color = accent,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(15.dp), tint = accent)
                    Text(
                        pin.zoneLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
                pin.distanceMeters?.takeIf { it > 0.0 }?.let { dist ->
                    val eta = pin.etaMinutes ?: 0
                    val distText = DeviceLocationTracker.formatDistancePersian(dist)
                    Text(
                        text = if (eta > 0) "• فاصله: $distText (~$eta دقیقه)" else "• $distText",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }

            if (pin.statusLabel.isNotBlank()) {
                Text(
                    pin.statusLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }

            if (pin.activeServiceSummary.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassInnerWell(shape = RoundedCornerShape(12.dp), accentTint = accent)
                ) {
                    Text(
                        text = "درخواست‌های فعال خانه: ${pin.activeServiceSummary}",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (linkedOffers.isNotEmpty()) {
                val governance = LocalDataGovernanceContext.current
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    linkedOffers.take(2).forEach { offer ->
                        val offerEval = governance.evaluateOffer(offer)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = StatusSuccessContainer.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.LocalOffer, contentDescription = null, tint = OnStatusSuccessContainer, modifier = Modifier.size(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${offer.title} (${offer.discountPercent}٪ تخفیف)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = OnStatusSuccessContainer,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                    Text(
                                        if (offerEval.isAllowed) formatCurrency(offer.discountedPrice)
                                        else com.example.data.security.DataAccessPolicyEngine.maskPricePersian(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = OnStatusSuccessContainer,
                                        maxLines = 1
                                    )
                                }
                                if (onBookOfferClick != null) {
                                    Button(
                                        onClick = {
                                            if (offerEval.isAllowed) onBookOfferClick(offer)
                                            else governance.onRequestUnlock(offerEval, offer.title)
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("inspector_book_offer_${offer.id}")
                                    ) {
                                        Text(if (offerEval.isAllowed) "رزرو" else "بازگشایی", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (pin.category == PresencePinCategory.MY_GPS && deviceLocation != null) {
                val providerLabel = DeviceLocationTracker.providerLabelPersian(deviceLocation.provider)
                val fixTime = DeviceLocationTracker.formatFixTimePersian(deviceLocation.timestamp)
                Text(
                    text = String.format(
                        java.util.Locale.US,
                        "مختصات واقعی: %.5f , %.5f (%s • ±%.0fم • %s)",
                        deviceLocation.latitude,
                        deviceLocation.longitude,
                        providerLabel,
                        deviceLocation.accuracyMeters,
                        fixTime
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            val context = LocalContext.current
            val pinGovernance = LocalDataGovernanceContext.current
            val isTechPin = pin.linkedTechnicianId != null ||
                pin.category in setOf(
                    PresencePinCategory.TECH_ONLINE,
                    PresencePinCategory.TECH_DISPATCHED,
                    PresencePinCategory.TECH_OFFLINE
                )
            val pinPhoneEval = if (isTechPin && pin.phone.isNotBlank()) {
                pinGovernance.evaluateTechPhoneByKey(
                    technicianId = pin.linkedTechnicianId.orEmpty(),
                    technicianName = pin.title,
                    technicianPhone = pin.phone
                )
            } else {
                com.example.data.security.AccessEvaluation.ALLOWED
            }
            val hasPhone = pin.phone.isNotBlank()
            val canNavigate = pin.latitude != null && pin.longitude != null && pin.category != PresencePinCategory.MY_GPS
            if (hasPhone && !pinPhoneEval.isAllowed) {
                MaskedContactBadge(
                    rawPhone = pin.phone,
                    evaluation = pinPhoneEval,
                    onUnlockClick = {
                        pinGovernance.onRequestUnlock(pinPhoneEval, "شماره تماس ${pin.title}")
                    },
                    testTag = "inspector_masked_phone"
                )
            }
            if ((hasPhone && pinPhoneEval.isAllowed) || canNavigate) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (hasPhone && pinPhoneEval.isAllowed) {
                        OutlinedButton(
                            onClick = {
                                if (pinGovernance.role == com.example.ui.viewmodel.UserRole.MANAGER && isTechPin) {
                                    pinGovernance.onAuditManagerPhoneAccess("تماس از نقشه با ${pin.title}")
                                }
                                try {
                                    val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${pin.phone}"))
                                    context.startActivity(dialIntent)
                                } catch (_: Throwable) {}
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Phone, contentDescription = "تماس با ${pin.title}", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(com.example.util.PersianDateUtil.toPersianDigits(pin.phone), maxLines = 1)
                        }
                    }
                    if (canNavigate) {
                        OutlinedButton(
                            onClick = { showNavChooser = true },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("inspector_navigate_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Navigation,
                                contentDescription = "مسیریابی به ${pin.title}",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("مسیریابی", maxLines = 1)
                        }
                    }
                }
            }
            pin.linkedVisitorLogId?.let { logId ->
                Button(
                    onClick = { onRecordVisitorExit(logId) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("map_record_visitor_exit")
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ثبت خروج مراجع")
                }
            }
            if (pin.linkedOrderId != null && onOpenOrderById != null) {
                Button(
                    onClick = { onOpenOrderById(pin.linkedOrderId) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("map_open_linked_order")
                ) {
                    Text("مشاهده سفارش ${pin.linkedOrderCode.orEmpty()}")
                }
            }
        }
    }

    if (showNavChooser && pin.latitude != null && pin.longitude != null) {
        NavigationAppsChooserDialog(
            destinationTitle = pin.title,
            destinationAddress = pin.subtitle,
            destinationLat = pin.latitude,
            destinationLng = pin.longitude,
            deviceLocation = deviceLocation,
            onDismiss = { showNavChooser = false }
        )
    }
}
