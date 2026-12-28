package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.RepairServiceCategory
import com.example.data.model.ServiceOfferEntity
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ServiceOfferBulletinCard(
    offer: ServiceOfferEntity,
    formatCurrency: (Long) -> String,
    currentUnitNumber: Int? = null,
    isTechnicianEditor: Boolean = false,
    isManagerModerator: Boolean = false,
    canBookOffers: Boolean = false,
    onBookOfferClick: ((ServiceOfferEntity) -> Unit)? = null,
    onEditOfferClick: ((ServiceOfferEntity) -> Unit)? = null,
    onToggleActiveClick: ((ServiceOfferEntity, Boolean) -> Unit)? = null,
    onToggleFeaturedClick: ((ServiceOfferEntity, Boolean) -> Unit)? = null,
    onDeleteOfferClick: ((ServiceOfferEntity) -> Unit)? = null
) {
    val context = LocalContext.current
    val governance = LocalDataGovernanceContext.current
    val effectiveRole = when {
        isManagerModerator -> com.example.ui.viewmodel.UserRole.MANAGER
        isTechnicianEditor -> com.example.ui.viewmodel.UserRole.TECHNICIAN
        else -> governance.role
    }
    val offerEval = governance.evaluateOffer(offer, overrideRole = effectiveRole)
    val phoneEval = governance.evaluateTechPhoneByKey(
        technicianId = offer.technicianId,
        technicianName = offer.technicianName,
        technicianPhone = offer.technicianPhone,
        overrideRole = effectiveRole
    )
    val now = System.currentTimeMillis()
    val available = offer.isAvailable(now)
    val alreadyClaimedByUnit = currentUnitNumber != null && offer.hasUnitClaimed(currentUnitNumber)

    LiquidGlassCard(
        shape = RoundedCornerShape(18.dp),
        tier = if (offer.isFeaturedByManager) GlassTier.DENSE else GlassTier.CARD,
        accentTint = if (offer.isFeaturedByManager) MaterialTheme.colorScheme.primary else null,
        elevation = if (offer.isFeaturedByManager) 5.dp else 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("service_offer_card_${offer.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (offer.isFeaturedByManager) {
                        Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.Star,
                                    contentDescription = "پیشنهاد ویژه",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "پیشنهاد ویژه ساختمان",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                    Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                        Text(
                            text = RepairServiceCategory.persianLabel(offer.serviceCategory),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Surface(shape = RoundedCornerShape(10.dp), color = StatusSuccessContainer) {
                    Text(
                        text = "${offer.discountPercent}٪ تخفیف",
                        color = OnStatusSuccessContainer,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(text = offer.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)

            if (offer.description.isNotBlank()) {
                Text(
                    text = offer.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (offer.originalPrice > offer.discountedPrice && offer.originalPrice > 0L) {
                    Text(
                        text = formatCurrency(offer.originalPrice),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textDecoration = TextDecoration.LineThrough
                    )
                }
                Text(
                    text = if (offerEval.isAllowed) {
                        formatCurrency(offer.discountedPrice)
                    } else {
                        com.example.data.security.DataAccessPolicyEngine.maskPricePersian()
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (offerEval.isAllowed) StatusSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.weight(1f))
                if (offer.promoCode.isNotBlank()) {
                    Surface(shape = RoundedCornerShape(8.dp), color = StatusWarningContainer) {
                        Text(
                            text = if (offerEval.isAllowed) {
                                "کد: ${offer.promoCode}"
                            } else {
                                "کد: ${com.example.data.security.DataAccessPolicyEngine.maskPromoCode(offer.promoCode)}"
                            },
                            color = OnStatusWarningContainer,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (!offerEval.isAllowed) {
                MaskedOfferLockBanner(
                    evaluation = offerEval,
                    onUnlockClick = {
                        governance.onRequestUnlock(offerEval, offer.title)
                    },
                    testTag = "offer_lock_banner_${offer.id}"
                )
            }

            Text(
                text = buildString {
                    append("ارائه‌دهنده: ${offer.technicianName}")
                    if (offer.companyName.isNotBlank()) append(" (${offer.companyName})")
                    append(" • ظرفیت باقیمانده: ${offer.remainingQuota()} از ${offer.maxRedemptions}")
                    if (offer.expiresAt > 0L) {
                        append(" • اعتبار تا ${PersianDateUtil.formatJalaliDate(offer.expiresAt)}")
                    }
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (offer.termsNote.isNotBlank()) {
                Text(
                    text = "شرایط: ${offer.termsNote}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (!available) {
                val reason = when {
                    !offer.isActive -> "متوقف‌شده"
                    offer.isSoldOut() -> "تکمیل ظرفیت"
                    else -> "منقضی‌شده"
                }
                Surface(shape = RoundedCornerShape(8.dp), color = StatusErrorContainer) {
                    Text(
                        text = "وضعیت: $reason",
                        color = OnStatusErrorContainer,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (offer.technicianPhone.isNotBlank()) {
                    if (phoneEval.isAllowed) {
                        OutlinedButton(
                            onClick = {
                                if (isManagerModerator) {
                                    governance.onAuditManagerPhoneAccess("تماس از آگهی با ${offer.technicianName}")
                                }
                                try {
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${offer.technicianPhone}")))
                                } catch (_: Throwable) {}
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Phone, contentDescription = "تماس با ${offer.technicianName}", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("تماس")
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                governance.onRequestUnlock(phoneEval, "شماره تماس ${offer.technicianName}")
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_unlock_offer_phone_${offer.id}")
                        ) {
                            Text("قفل تماس", maxLines = 1)
                        }
                    }
                }

                if (canBookOffers && onBookOfferClick != null) {
                    Button(
                        onClick = {
                            if (offerEval.isAllowed) {
                                onBookOfferClick(offer)
                            } else {
                                governance.onRequestUnlock(offerEval, offer.title)
                            }
                        },
                        enabled = if (offerEval.isAllowed) (available && !alreadyClaimedByUnit) else true,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_book_offer_${offer.id}")
                    ) {
                        Text(
                            text = when {
                                !offerEval.isAllowed -> "پرداخت و بازگشایی"
                                alreadyClaimedByUnit -> "قبلاً رزرو شده"
                                !available -> "غیرقابل رزرو"
                                else -> "رزرو با ${offer.discountPercent}٪ تخفیف"
                            },
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (isManagerModerator && onToggleFeaturedClick != null) {
                    IconButton(
                        onClick = { onToggleFeaturedClick(offer, !offer.isFeaturedByManager) },
                        modifier = Modifier.size(48.dp).testTag("btn_feature_offer_${offer.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = if (offer.isFeaturedByManager) "برداشتن سنجاق ویژه" else "سنجاق به‌عنوان ویژه",
                            tint = if (offer.isFeaturedByManager) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (isTechnicianEditor && onEditOfferClick != null) {
                    IconButton(
                        onClick = { onEditOfferClick(offer) },
                        modifier = Modifier.size(48.dp).testTag("btn_edit_offer_${offer.id}")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "ویرایش آگهی", tint = MaterialTheme.colorScheme.primary)
                    }
                }

                if ((isTechnicianEditor || isManagerModerator) && onToggleActiveClick != null) {
                    IconButton(
                        onClick = { onToggleActiveClick(offer, !offer.isActive) },
                        modifier = Modifier.size(48.dp).testTag("btn_toggle_offer_${offer.id}")
                    ) {
                        Icon(
                            imageVector = if (offer.isActive) Icons.Default.PauseCircleOutline else Icons.Default.PlayCircleOutline,
                            contentDescription = if (offer.isActive) "توقف موقت" else "فعال‌سازی مجدد",
                            tint = if (offer.isActive) StatusWarning else StatusSuccess
                        )
                    }
                }

                if ((isTechnicianEditor || isManagerModerator) && onDeleteOfferClick != null) {
                    IconButton(
                        onClick = { onDeleteOfferClick(offer) },
                        modifier = Modifier.size(48.dp).testTag("btn_delete_offer_${offer.id}")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "حذف آگهی", tint = StatusError)
                    }
                }
            }
        }
    }
}
