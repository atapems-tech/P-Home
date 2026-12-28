package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.RepairServiceCategory
import com.example.data.model.ServiceOfferEntity
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ServiceOffersBulletinBoard(
    offers: List<ServiceOfferEntity>,
    formatCurrency: (Long) -> String,
    currentUnitNumber: Int? = null,
    isTechnicianEditor: Boolean = false,
    isManagerModerator: Boolean = false,
    canBookOffers: Boolean = false,
    onCreateOfferClick: (() -> Unit)? = null,
    onBookOfferClick: ((ServiceOfferEntity) -> Unit)? = null,
    onEditOfferClick: ((ServiceOfferEntity) -> Unit)? = null,
    onToggleActiveClick: ((ServiceOfferEntity, Boolean) -> Unit)? = null,
    onToggleFeaturedClick: ((ServiceOfferEntity, Boolean) -> Unit)? = null,
    onDeleteOfferClick: ((ServiceOfferEntity) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf("ALL") }
    var onlyAvailable by remember { mutableStateOf(!isTechnicianEditor && !isManagerModerator) }

    val filtered = remember(offers, selectedCategory, onlyAvailable) {
        val now = System.currentTimeMillis()
        offers.filter { offer ->
            val catOk = selectedCategory == "ALL" || offer.serviceCategory == selectedCategory
            val availOk = !onlyAvailable || offer.isAvailable(now)
            catOk && availOk
        }.sortedWith(
            compareByDescending<ServiceOfferEntity> { it.isFeaturedByManager }
                .thenByDescending { it.isAvailable() }
                .thenByDescending { it.discountPercent }
                .thenByDescending { it.updatedAt }
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("service_offers_bulletin_board"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.32f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.LocalOffer,
                    contentDescription = "تابلو تخفیف‌های سرویس‌کاران",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "تابلو اعلانات خدمات تخفیف‌دار سرویس‌کاران",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "${offers.count { it.isAvailable() }} پیشنهاد فعال قابل رزرو با تعرفه ویژه مجتمع",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isTechnicianEditor && onCreateOfferClick != null) {
                    Button(
                        onClick = onCreateOfferClick,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_create_service_offer")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("آگهی جدید")
                    }
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FilterChip(
                selected = selectedCategory == "ALL",
                onClick = { selectedCategory = "ALL" },
                label = { Text("همه (${offers.size})") },
                modifier = Modifier.heightIn(min = 48.dp).testTag("offer_filter_ALL")
            )
            RepairServiceCategory.OPTIONS.forEach { (key, label) ->
                val count = offers.count { it.serviceCategory == key }
                if (count > 0 || isTechnicianEditor) {
                    FilterChip(
                        selected = selectedCategory == key,
                        onClick = { selectedCategory = key },
                        label = { Text(if (count > 0) "$label ($count)" else label) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("offer_filter_$key")
                    )
                }
            }
            FilterChip(
                selected = onlyAvailable,
                onClick = { onlyAvailable = !onlyAvailable },
                label = { Text("فقط فعال‌ها") },
                modifier = Modifier.heightIn(min = 48.dp).testTag("offer_filter_only_available")
            )
        }

        if (filtered.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("empty_service_offers_card")
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (isTechnicianEditor) {
                            "هنوز آگهی تخفیف‌داری در تابلو منتشر نکرده‌اید."
                        } else {
                            "در حال حاضر پیشنهاد تخفیف‌دار فعالی در این دسته وجود ندارد."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (isTechnicianEditor) {
                            "با ثبت سرویس‌های دوره‌ای یا تعمیراتی همراه با درصد تخفیف، سفارش‌های بیشتری از واحدها و مشاعات جذب کنید."
                        } else {
                            "سرویس‌کاران تاییدشده می‌توانند خدمات تخفیف‌دار فصلی خود را اینجا به ساکنین و مدیر ساختمان اعلام کنند."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isTechnicianEditor && onCreateOfferClick != null) {
                        Button(
                            onClick = onCreateOfferClick,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("انتشار اولین آگهی تخفیف‌دار")
                        }
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                filtered.forEach { offer ->
                    ServiceOfferBulletinCard(
                        offer = offer,
                        formatCurrency = formatCurrency,
                        currentUnitNumber = currentUnitNumber,
                        isTechnicianEditor = isTechnicianEditor,
                        isManagerModerator = isManagerModerator,
                        canBookOffers = canBookOffers,
                        onBookOfferClick = onBookOfferClick,
                        onEditOfferClick = onEditOfferClick,
                        onToggleActiveClick = onToggleActiveClick,
                        onToggleFeaturedClick = onToggleFeaturedClick,
                        onDeleteOfferClick = onDeleteOfferClick
                    )
                }
            }
        }
    }
}

@Composable
fun LiveMapOffersStrip(
    offers: List<ServiceOfferEntity>,
    formatCurrency: (Long) -> String,
    canBookOffers: Boolean,
    onBookOfferClick: (ServiceOfferEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val active = remember(offers) {
        val now = System.currentTimeMillis()
        offers.filter { it.isAvailable(now) }
            .sortedByDescending { it.isFeaturedByManager }
    }
    if (active.isEmpty()) return

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "تابلو تخفیف زنده سرویس‌کاران (${active.size} آگهی فعال)",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            active.forEach { offer ->
                val governance = LocalDataGovernanceContext.current
                val offerEval = governance.evaluateOffer(offer)
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, StatusSuccess.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .width(248.dp)
                        .testTag("map_offer_card_${offer.id}")
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = offer.title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(shape = RoundedCornerShape(6.dp), color = StatusSuccessContainer) {
                                Text(
                                    text = "${offer.discountPercent}%-",
                                    color = OnStatusSuccessContainer,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        val priceLabel = if (offerEval.isAllowed) {
                            formatCurrency(offer.discountedPrice)
                        } else {
                            com.example.data.security.DataAccessPolicyEngine.maskPricePersian()
                        }
                        Text(
                            text = "${offer.technicianName} • $priceLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (canBookOffers) {
                            Button(
                                onClick = {
                                    if (offerEval.isAllowed) {
                                        onBookOfferClick(offer)
                                    } else {
                                        governance.onRequestUnlock(offerEval, offer.title)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_map_book_offer_${offer.id}")
                            ) {
                                Text(
                                    text = if (offerEval.isAllowed) "رزرو با تخفیف" else "پرداخت و بازگشایی",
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
    }
}
