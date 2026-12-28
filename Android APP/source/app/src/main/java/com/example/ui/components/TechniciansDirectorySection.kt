package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WorkHistory
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderStatus
import com.example.data.model.RepairServiceCategory
import com.example.data.model.TechnicianEntity
import com.example.data.repository.TechnicianResumeProfile
import com.example.data.repository.TechnicianReview
import com.example.ui.theme.OnStatusErrorContainer
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.util.PersianDateUtil

/**
 * بخش اختصاصی «سرویس‌کاران و متخصصین» در پنل تعمیرات و نگهداری (مدیر و ساکن):
 * نمایش امتیازها، نظرات ساکنان، سابقه کاری در ساختمان، رزومه فنی، فیلتر تخصص و ثبت نظر مستقیم
 */
private const val DIRECTORY_PAGE_SIZE = 25

@Composable
fun TechniciansDirectorySection(
    technicians: List<TechnicianEntity>,
    resumes: Map<String, TechnicianResumeProfile> = emptyMap(),
    reviews: List<TechnicianReview> = emptyList(),
    repairOrders: List<RepairOrderEntity> = emptyList(),
    isManagerMode: Boolean,
    onOpenTechnicianProfile: (TechnicianEntity) -> Unit,
    onRateTechnicianClick: (TechnicianEntity) -> Unit,
    onAddTechnicianClick: (() -> Unit)? = null,
    onEditTechnicianClick: ((TechnicianEntity) -> Unit)? = null,
    onToggleVerifyTechnician: ((techId: String, verified: Boolean) -> Unit)? = null,
    totalFilteredCountOverride: Int? = null,
    totalTechniciansCountOverride: Int? = null,
    totalOnlineCountOverride: Int? = null,
    allTechniciansForHistory: List<TechnicianEntity>? = null,
    onQueryParamsChanged: ((query: String, categoryFilter: String, limit: Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf("ALL") }
    var onlyBuildingHistory by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf("RATING") } // RATING, JOBS, ONLINE
    var visibleCount by remember { mutableIntStateOf(DIRECTORY_PAGE_SIZE) }

    val normalizedQuery = remember(searchQuery) { PersianDateUtil.toLatinDigits(searchQuery.trim()) }
    LaunchedEffect(normalizedQuery, categoryFilter, visibleCount, onQueryParamsChanged) {
        onQueryParamsChanged?.invoke(normalizedQuery, categoryFilter, visibleCount)
    }

    val isDbPaged = onQueryParamsChanged != null && !onlyBuildingHistory
    val sourceTechnicians = remember(technicians, allTechniciansForHistory, onlyBuildingHistory) {
        if (onlyBuildingHistory && allTechniciansForHistory != null) allTechniciansForHistory else technicians
    }

    // Pre-index reviews and repair orders once for O(N + R + O) instead of O(N * (R + O))
    val enriched = remember(sourceTechnicians, resumes, reviews, repairOrders) {
        val reviewsById = HashMap<String, MutableList<TechnicianReview>>()
        val reviewsByName = HashMap<String, MutableList<TechnicianReview>>()
        reviews.forEach { rev ->
            if (rev.technicianId.isNotBlank()) reviewsById.getOrPut(rev.technicianId) { mutableListOf() }.add(rev)
            val normName = rev.technicianName.trim().lowercase(java.util.Locale.ROOT)
            if (normName.isNotEmpty()) reviewsByName.getOrPut(normName) { mutableListOf() }.add(rev)
        }

        val ordersByTechId = HashMap<String, MutableList<RepairOrderEntity>>()
        val ordersByPhone = HashMap<String, MutableList<RepairOrderEntity>>()
        val ordersByName = HashMap<String, MutableList<RepairOrderEntity>>()
        repairOrders.forEach { order ->
            if (order.technicianId.isNotBlank()) {
                ordersByTechId.getOrPut(order.technicianId) { mutableListOf() }.add(order)
            }
            val phone = PersianDateUtil.toLatinDigits(order.technicianPhone).filter { it.isDigit() }
            if (phone.length >= 8) ordersByPhone.getOrPut(phone) { mutableListOf() }.add(order)
            val normName = order.technicianName.trim().lowercase(java.util.Locale.ROOT)
            if (normName.isNotEmpty()) ordersByName.getOrPut(normName) { mutableListOf() }.add(order)
        }

        sourceTechnicians.map { tech ->
            val normName = tech.fullName.trim().lowercase(java.util.Locale.ROOT)
            val cleanPhone = PersianDateUtil.toLatinDigits(tech.phoneNumber).filter { it.isDigit() }

            val techReviewSet = LinkedHashSet<TechnicianReview>()
            if (tech.id.isNotBlank()) reviewsById[tech.id]?.let(techReviewSet::addAll)
            if (normName.isNotEmpty()) reviewsByName[normName]?.let(techReviewSet::addAll)
            val techReviews = techReviewSet.sortedByDescending { it.timestamp }

            val matchedOrderSet = LinkedHashSet<RepairOrderEntity>()
            if (tech.id.isNotBlank()) ordersByTechId[tech.id]?.let(matchedOrderSet::addAll)
            if (cleanPhone.length >= 8) ordersByPhone[cleanPhone]?.filter { it.technicianId.isBlank() }?.let(matchedOrderSet::addAll)
            if (normName.isNotEmpty()) ordersByName[normName]?.filter { it.technicianId.isBlank() }?.let(matchedOrderSet::addAll)

            val avgRating = if (techReviews.isEmpty()) tech.ratingAverage else techReviews.map { it.rating }.average()
            val completedInBuilding = matchedOrderSet.count { it.status in listOf(RepairOrderStatus.COMPLETED, RepairOrderStatus.PAID) }
            val totalJobs = maxOf(tech.completedJobsCount, completedInBuilding)
            TechnicianDirectoryEntry(
                tech = tech,
                resume = resumes[tech.id],
                reviews = techReviews,
                averageRating = avgRating,
                completedJobs = totalJobs,
                ordersInBuilding = matchedOrderSet.size
            )
        }
    }

    val filtered = remember(enriched, searchQuery, categoryFilter, onlyBuildingHistory, sortMode, isDbPaged) {
        val base = if (isDbPaged) {
            enriched
        } else {
            val q = searchQuery.trim()
            val latinDigitsQuery = PersianDateUtil.toLatinDigits(q).filter { it.isDigit() }
            enriched.filter { entry ->
                val matchesBuilding = !onlyBuildingHistory || entry.ordersInBuilding > 0
                val matchesCat = categoryFilter == "ALL" || entry.tech.matchesCategory(categoryFilter)
                val normalizedPhone = PersianDateUtil.toLatinDigits(entry.tech.phoneNumber).filter { it.isDigit() }
                val matchesSearch = q.isBlank() ||
                    entry.tech.fullName.contains(q, ignoreCase = true) ||
                    entry.tech.companyName.contains(q, ignoreCase = true) ||
                    (latinDigitsQuery.isNotEmpty() && normalizedPhone.contains(latinDigitsQuery)) ||
                    entry.tech.specialtiesPersianLabel().contains(q, ignoreCase = true)
                matchesBuilding && matchesCat && matchesSearch
            }
        }
        when (sortMode) {
            "JOBS" -> base.sortedByDescending { it.completedJobs }
            "ONLINE" -> base.sortedWith(compareByDescending<TechnicianDirectoryEntry> { it.tech.isOnline }.thenByDescending { it.averageRating })
            else -> base.sortedWith(compareByDescending<TechnicianDirectoryEntry> { it.averageRating }.thenByDescending { it.reviews.size })
        }
    }

    val displayed = remember(filtered, visibleCount, isDbPaged) {
        if (isDbPaged) filtered else filtered.take(visibleCount)
    }
    val remainingCount = if (isDbPaged && totalFilteredCountOverride != null) {
        (totalFilteredCountOverride - displayed.size).coerceAtLeast(0)
    } else {
        (filtered.size - displayed.size).coerceAtLeast(0)
    }

    val totalTechniciansCount = totalTechniciansCountOverride ?: sourceTechnicians.size
    val onlineCount = remember(enriched, totalOnlineCountOverride) {
        totalOnlineCountOverride ?: enriched.count { it.tech.isOnline }
    }
    val globalAvg = remember(enriched) { if (enriched.isEmpty()) 0.0 else enriched.map { it.averageRating }.average() }
    val globalAvgText = PersianDateUtil.toPersianDigits(String.format(java.util.Locale.US, "%.1f", globalAvg))

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RepairKpiCard("متخصصین", "${PersianDateUtil.formatInt(totalTechniciansCount)} نفر", StatusInfo, Modifier.weight(1f))
            RepairKpiCard("آنلاین اکنون", "${PersianDateUtil.formatInt(onlineCount)} نفر", StatusSuccess, Modifier.weight(1f))
            RepairKpiCard("میانگین امتیاز", if (enriched.isEmpty()) "—" else "$globalAvgText / ۵", StatusWarning, Modifier.weight(1.1f))
        }

        if (isManagerMode && onAddTechnicianClick != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onAddTechnicianClick,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("directory_add_technician_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("ثبت سرویس‌کار / متخصص جدید", fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = searchQuery,
            onValueChange = {
                searchQuery = it
                visibleCount = DIRECTORY_PAGE_SIZE
            },
            placeholder = { Text("جستجو در نام، شرکت یا تخصص سرویس‌کار...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = if (searchQuery.isNotBlank()) {
                {
                    IconButton(
                        onClick = {
                            searchQuery = ""
                            visibleCount = DIRECTORY_PAGE_SIZE
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "پاک کردن جستجو")
                    }
                }
            } else null,
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("technicians_directory_search_input")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = onlyBuildingHistory,
                onClick = {
                    onlyBuildingHistory = !onlyBuildingHistory
                    visibleCount = DIRECTORY_PAGE_SIZE
                },
                label = { Text("منتخب ساختمان", fontSize = 11.sp) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("tech_dir_filter_BUILDING")
            )
            (listOf("ALL" to "همه") + RepairServiceCategory.OPTIONS).forEach { (key, label) ->
                FilterChip(
                    selected = categoryFilter == key,
                    onClick = {
                        categoryFilter = key
                        visibleCount = DIRECTORY_PAGE_SIZE
                    },
                    label = { Text(label, fontSize = 11.sp) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("tech_dir_filter_$key")
                )
            }
            listOf(
                "RATING" to "برترین امتیاز",
                "JOBS" to "بیشترین سابقه",
                "ONLINE" to "آنلاین‌ها"
            ).forEach { (key, label) ->
                FilterChip(
                    selected = sortMode == key,
                    onClick = {
                        sortMode = key
                        visibleCount = DIRECTORY_PAGE_SIZE
                    },
                    label = { Text(label, fontSize = 11.sp) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("tech_dir_sort_$key")
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Engineering, contentDescription = "لیست سرویس‌کاران", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                            Text(
                                text = if (totalTechniciansCount == 0) "هنوز سرویس‌کاری در سامانه ثبت نشده است." else "نتیجه‌ای با این فیلتر پیدا نشد.",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "پس از ثبت سرویس‌کار، ساکنان و مدیر می‌توانند رزومه، سوابق تعمیر و نظرات را اینجا مشاهده و امتیازدهی کنند.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(displayed, key = { it.tech.id }) { entry ->
                    TechnicianDirectoryCard(
                        entry = entry,
                        isManagerMode = isManagerMode,
                        onOpenProfile = { onOpenTechnicianProfile(entry.tech) },
                        onRateClick = { onRateTechnicianClick(entry.tech) },
                        onEditClick = onEditTechnicianClick?.let { cb -> { cb(entry.tech) } },
                        onToggleVerifyClick = onToggleVerifyTechnician?.let { cb -> { cb(entry.tech.id, !entry.tech.isVerified) } }
                    )
                }
                if (remainingCount > 0) {
                    item {
                        OutlinedButton(
                            onClick = { visibleCount += DIRECTORY_PAGE_SIZE },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("tech_dir_load_more_button")
                        ) {
                            Text(
                                text = "نمایش بیشتر (${PersianDateUtil.formatInt(remainingCount)} متخصص دیگر)",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class TechnicianDirectoryEntry(
    val tech: TechnicianEntity,
    val resume: TechnicianResumeProfile?,
    val reviews: List<TechnicianReview>,
    val averageRating: Double,
    val completedJobs: Int,
    val ordersInBuilding: Int
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TechnicianDirectoryCard(
    entry: TechnicianDirectoryEntry,
    isManagerMode: Boolean,
    onOpenProfile: () -> Unit,
    onRateClick: () -> Unit,
    onEditClick: (() -> Unit)?,
    onToggleVerifyClick: (() -> Unit)?
) {
    val tech = entry.tech
    val avgText = PersianDateUtil.toPersianDigits(String.format(java.util.Locale.US, "%.1f", entry.averageRating))
    val latestReview = entry.reviews.firstOrNull()

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenProfile)
            .testTag("tech_dir_card_${tech.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = technicianDisplayInitial(tech.fullName),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = tech.fullName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (tech.isVerified) {
                            Icon(Icons.Default.Verified, contentDescription = "تأیید صلاحیت‌شده", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        }
                    }
                    Text(
                        text = listOfNotNull(
                            tech.specialtiesPersianLabel(),
                            tech.companyName.takeIf { it.isNotBlank() }
                        ).joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (tech.isOnline) StatusSuccessContainer else StatusErrorContainer
                ) {
                    Text(
                        text = if (tech.isOnline) "آنلاین" else "آفلاین",
                        color = if (tech.isOnline) OnStatusSuccessContainer else OnStatusErrorContainer,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Metrics chips
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(shape = RoundedCornerShape(8.dp), color = StatusWarning.copy(alpha = 0.14f)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Default.Star, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(14.dp))
                        Text(
                            text = "$avgText (${PersianDateUtil.formatInt(entry.reviews.size)} نظر)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)) {
                    Text(
                        text = "${PersianDateUtil.formatInt(entry.completedJobs)} کار انجام‌شده",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                val expYears = entry.resume?.yearsOfExperience ?: 0
                if (expYears > 0) {
                    Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Default.Badge, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                            Text(
                                text = "${PersianDateUtil.formatInt(expYears)} سال",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
                if (tech.isVerified) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = StatusSuccessContainer.copy(alpha = 0.8f),
                        modifier = Modifier.testTag("tech_dir_warranty_badge_${tech.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(13.dp), tint = StatusSuccess)
                            Text(
                                text = "بیمه و ضمانت کیفیت P-Home",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = OnStatusSuccessContainer
                            )
                        }
                    }
                }
            }

            // Latest review snippet
            if (latestReview != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val author = latestReview.reviewerName.ifBlank {
                            if (latestReview.reviewerRole.equals("MANAGER", true)) "مدیر ساختمان" else "ساکن"
                        }
                        Text(
                            text = "آخرین نظر ($author • ★ ${PersianDateUtil.formatInt(latestReview.rating)}):",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val body = latestReview.comment.ifBlank { latestReview.tags.joinToString(" • ") }
                        if (body.isNotBlank()) {
                            Text(body, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            } else {
                val bioText = entry.resume?.bio.orEmpty()
                if (bioText.isNotBlank()) {
                    Text(
                        text = bioText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenProfile,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .heightIn(min = 48.dp)
                        .testTag("tech_dir_open_resume_${tech.id}")
                ) {
                    Icon(Icons.Default.WorkHistory, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("رزومه و سابقه", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onRateClick,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("tech_dir_rate_${tech.id}")
                ) {
                    Icon(Icons.Default.RateReview, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("امتیاز و نظر", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }

            if (isManagerMode && (onEditClick != null || onToggleVerifyClick != null)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onEditClick != null) {
                        OutlinedButton(
                            onClick = onEditClick,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("ویرایش پروفایل", fontSize = 11.sp)
                        }
                    }
                    if (onToggleVerifyClick != null) {
                        OutlinedButton(
                            onClick = onToggleVerifyClick,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = if (tech.isVerified) "تعلیق تأیید" else "تأیید صلاحیت",
                                fontSize = 11.sp,
                                color = if (tech.isVerified) StatusError else StatusSuccess
                            )
                        }
                    }
                }
            }
        }
    }
}
