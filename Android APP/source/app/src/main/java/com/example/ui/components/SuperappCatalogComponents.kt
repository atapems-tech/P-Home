package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.RepairOrderScope
import com.example.data.model.RepairUrgency
import com.example.ui.theme.OnStatusInfoContainer
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusInfoContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import com.example.util.HandymanBundleEstimate
import com.example.util.MatchedTechnicianRecommendation
import com.example.util.PersianDateUtil
import com.example.util.ServiceSuperappCatalog
import com.example.util.SuperappCategoryGroup
import com.example.util.SuperappCategoryMeta
import com.example.util.SuperappSubService
import java.util.Locale

@Composable
fun HandymanBundlePromoCard(
    onLaunchBundle: () -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(
        shape = RoundedCornerShape(20.dp),
        tier = GlassTier.CARD,
        accentTint = MaterialTheme.colorScheme.secondary,
        elevation = 5.dp,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onLaunchBundle)
            .testTag("handyman_bundle_promo_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                        )
                    )
                )
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Handyman,
                        contentDescription = "پکیج آچار فرانسه",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "پکیج آچار فرانسه",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(shape = RoundedCornerShape(999.dp), color = StatusWarningContainer) {
                            Text(
                                text = "تا ۱۵٪ تخفیف",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = OnStatusWarningContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "چند خرده‌کاری هم‌زمان (شیرآلات، برق، قفل، نصب...) در یک سفارش با بیمه کیفیت",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun TransparentEstimateCard(
    estimate: HandymanBundleEstimate,
    formatCurrency: (Long) -> String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = StatusInfoContainer.copy(alpha = 0.55f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("transparent_price_estimate_card")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = OnStatusInfoContainer, modifier = Modifier.size(16.dp))
                    Text(
                        text = "برآورد شفاف هزینه پیش از ثبت",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = OnStatusInfoContainer
                    )
                }
                if (estimate.discountPercent > 0) {
                    Surface(shape = RoundedCornerShape(8.dp), color = StatusSuccessContainer) {
                        Text(
                            text = "${PersianDateUtil.formatInt(estimate.discountPercent)}٪ تخفیف آچار فرانسه",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnStatusSuccessContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Text(
                text = "${formatCurrency(estimate.discountedMin)} تا ${formatCurrency(estimate.discountedMax)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary
            )
            val urgencyNote = when (estimate.urgency.uppercase()) {
                RepairUrgency.EMERGENCY -> "شامل ضریب اعزام اورژانسی (۵۰٪)"
                RepairUrgency.HIGH -> "شامل ضریب اعزام فوری (۲۵٪)"
                else -> "اجرت پایه عادی • فاکتور نهایی پس از بازدید تأیید می‌شود"
            }
            Text(
                text = urgencyNote,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun InsuranceWarrantyBadgeCard(
    warrantyDays: Int,
    insuranceSummary: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = StatusSuccessContainer.copy(alpha = 0.55f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("insurance_warranty_badge_card")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(StatusSuccess.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.VerifiedUser,
                    contentDescription = "بیمه و ضمانت کیفیت",
                    tint = OnStatusSuccessContainer,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "بیمه و ضمانت کیفیت ${PersianDateUtil.formatInt(warrantyDays)} روزه P-Home",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = OnStatusSuccessContainer
                )
                Text(
                    text = insuranceSummary.ifBlank { "تمامی خدمات با پشتیبانی و ضمانت رضایت ارائه می‌شوند." },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MatchedTechnicianPreviewCard(
    recommendation: MatchedTechnicianRecommendation,
    isSelected: Boolean,
    onSelect: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val tech = recommendation.technician
    val ratingText = PersianDateUtil.toPersianDigits(String.format(Locale.US, "%.1f", tech.ratingAverage))
    LiquidGlassCard(
        shape = RoundedCornerShape(14.dp),
        tier = if (isSelected) GlassTier.CARD else GlassTier.SUBTLE,
        accentTint = if (isSelected) MaterialTheme.colorScheme.primary else null,
        elevation = if (isSelected) 4.dp else 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .then(if (onSelect != null) Modifier.clickable(onClick = onSelect) else Modifier)
            .testTag("matched_tech_card_${tech.id}")
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = tech.fullName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (tech.isVerified) {
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = "متخصص تأییدشده",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Star, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(14.dp))
                    Text(ratingText, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    if (isSelected) {
                        Icon(Icons.Default.CheckCircle, contentDescription = "انتخاب‌شده", tint = StatusSuccess, modifier = Modifier.size(18.dp))
                    }
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                recommendation.matchReasons.forEach { reason ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    ) {
                        Text(
                            text = reason,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SuperappCategoryVisualCard(
    meta: SuperappCategoryMeta,
    isExpanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(
        shape = RoundedCornerShape(18.dp),
        tier = GlassTier.CARD,
        accentTint = if (isExpanded) MaterialTheme.colorScheme.primary else null,
        elevation = if (isExpanded) 6.dp else 3.dp,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("superapp_cat_card_${meta.key}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = repairServiceCategoryIcon(meta.key),
                    contentDescription = meta.title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = meta.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (meta.isInsured) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = "تحت پوشش بیمه",
                            tint = StatusSuccess,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Text(
                    text = meta.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${PersianDateUtil.formatInt(meta.subServices.size)} خدمت • ضمانت ${PersianDateUtil.formatInt(meta.warrantyDays)} روزه",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun SuperappServiceCatalogDialog(
    formatCurrency: (Long) -> String,
    onDismiss: () -> Unit,
    onSelectCategoryForWizard: (categoryKey: String, preselectedSubIds: List<String>, handymanMode: Boolean) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf(SuperappCategoryGroup.ALL) }
    var scopeFilter by remember { mutableStateOf("ALL") }
    var popularOnly by remember { mutableStateOf(false) }
    var expandedCategoryKey by remember { mutableStateOf<String?>(null) }

    val filteredCategories = remember(searchQuery, selectedGroup, scopeFilter, popularOnly) {
        ServiceSuperappCatalog.searchCatalog(
            query = searchQuery,
            group = selectedGroup,
            popularOnly = popularOnly,
            scopeFilter = scopeFilter
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 620.dp)
                .heightIn(max = 820.dp)
                .testTag("superapp_service_catalog_dialog")
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "سوپراپ خدمات منزل و ساختمان",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${PersianDateUtil.formatInt(ServiceSuperappCatalog.categories.size)} دسته اصلی • ${PersianDateUtil.formatInt(ServiceSuperappCatalog.allSubServices.size)} خدمت با بیمه و ضمانت",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "بستن کاتالوگ")
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("جستجو: مبل‌شویی، کارواش نانو، پکیج، پرستاری...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = if (searchQuery.isNotBlank()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "پاک کردن جستجو")
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("superapp_catalog_search_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SuperappCategoryGroup.entries.forEach { group ->
                        FilterChip(
                            selected = selectedGroup == group,
                            onClick = { selectedGroup = group },
                            label = { Text(group.persianLabel, fontSize = 11.sp) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = popularOnly,
                        onClick = { popularOnly = !popularOnly },
                        label = { Text("پرمصرف‌ترین", fontSize = 11.sp) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    FilterChip(
                        selected = scopeFilter == RepairOrderScope.COMMON_AREA,
                        onClick = {
                            scopeFilter = if (scopeFilter == RepairOrderScope.COMMON_AREA) "ALL" else RepairOrderScope.COMMON_AREA
                        },
                        label = { Text("مشاعات ساختمان", fontSize = 11.sp) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    FilterChip(
                        selected = scopeFilter == RepairOrderScope.PRIVATE_UNIT,
                        onClick = {
                            scopeFilter = if (scopeFilter == RepairOrderScope.PRIVATE_UNIT) "ALL" else RepairOrderScope.PRIVATE_UNIT
                        },
                        label = { Text("اختصاصی واحد", fontSize = 11.sp) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }

                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "handyman_promo") {
                        HandymanBundlePromoCard(
                            onLaunchBundle = {
                                onSelectCategoryForWizard("GENERAL", emptyList(), true)
                            }
                        )
                    }

                    if (filteredCategories.isEmpty()) {
                        item(key = "empty_catalog") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("خدمتی با این جستجو پیدا نشد.", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    } else {
                        items(filteredCategories, key = { it.key }) { catMeta ->
                            val isExpanded = expandedCategoryKey == catMeta.key || searchQuery.isNotBlank()
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                SuperappCategoryVisualCard(
                                    meta = catMeta,
                                    isExpanded = isExpanded,
                                    onClick = {
                                        expandedCategoryKey = if (expandedCategoryKey == catMeta.key) null else catMeta.key
                                    }
                                )
                                AnimatedVisibility(
                                    visible = isExpanded,
                                    enter = fadeIn(spring()),
                                    exit = fadeOut(spring())
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            catMeta.subServices.forEachIndexed { idx, sub ->
                                                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 2.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                        Text(
                                                            text = sub.title,
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        Text(
                                                            text = sub.shortHint,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                        Text(
                                                            text = "${formatCurrency(sub.minPriceToman)} تا ${formatCurrency(sub.maxPriceToman)}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.primary
                                                        )
                                                    }
                                                    Button(
                                                        onClick = {
                                                            onSelectCategoryForWizard(catMeta.key, listOf(sub.id), false)
                                                        },
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier
                                                            .heightIn(min = 48.dp)
                                                            .testTag("catalog_book_sub_${sub.id}")
                                                    ) {
                                                        Text("رزرو", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    onSelectCategoryForWizard(catMeta.key, emptyList(), false)
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                            ) {
                                                Text("ثبت سفارش دلخواه در «${catMeta.title}»", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("بستن")
                    }
                }
            }
        }
    }
}
