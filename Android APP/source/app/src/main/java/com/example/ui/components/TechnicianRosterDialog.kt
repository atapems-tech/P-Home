package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.data.model.RepairServiceCategory
import com.example.data.model.TechnicianEntity
import com.example.data.repository.TechnicianReview
import com.example.ui.theme.OnStatusErrorContainer
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.BuildingViewModel
import com.example.ui.viewmodel.UserRole
import com.example.util.PersianDateUtil
import java.util.Locale

private const val ROSTER_PAGE_SIZE = 25

@Composable
fun TechnicianRosterDialog(
    technicians: List<TechnicianEntity>,
    reviews: List<TechnicianReview> = emptyList(),
    onDismiss: () -> Unit,
    onAddTechnicianClick: () -> Unit,
    onEditTechnicianClick: (TechnicianEntity) -> Unit,
    onToggleVerifyTechnician: (techId: String, verified: Boolean) -> Unit,
    onSwitchToTechnicianView: (techId: String) -> Unit,
    onViewTechnicianProfile: ((TechnicianEntity) -> Unit)? = null,
    allowUserSwitching: Boolean = BuildConfig.DEBUG,
    totalFilteredCountOverride: Int? = null,
    onQueryParamsChanged: ((query: String, statusFilter: String, categoryFilter: String, limit: Int) -> Unit)? = null
) {
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") } // ALL, ONLINE, VERIFIED, PENDING_VERIFY
    var categoryFilter by remember { mutableStateOf("ALL") }
    var visibleCount by remember { mutableIntStateOf(ROSTER_PAGE_SIZE) }

    LaunchedEffect(searchQuery, statusFilter, categoryFilter, visibleCount, onQueryParamsChanged != null) {
        onQueryParamsChanged?.invoke(
            PersianDateUtil.toLatinDigits(searchQuery.trim()),
            statusFilter,
            categoryFilter,
            visibleCount
        )
    }

    // Pre-index reviews once for O(N + R) lookup instead of O(N * R) filtering per card
    val reviewsByTechKey = remember(reviews) {
        val byId = HashMap<String, MutableList<TechnicianReview>>()
        val byName = HashMap<String, MutableList<TechnicianReview>>()
        reviews.forEach { review ->
            if (review.technicianId.isNotBlank()) {
                byId.getOrPut(review.technicianId) { mutableListOf() }.add(review)
            }
            val normName = review.technicianName.trim().lowercase(Locale.ROOT)
            if (normName.isNotEmpty()) {
                byName.getOrPut(normName) { mutableListOf() }.add(review)
            }
        }
        byId to byName
    }

    val isDbPaged = onQueryParamsChanged != null
    val filtered = remember(technicians, searchQuery, statusFilter, categoryFilter, isDbPaged) {
        if (isDbPaged) {
            technicians
        } else {
            val q = searchQuery.trim()
            val digitsQuery = PersianDateUtil.toLatinDigits(q).filter { it.isDigit() }
            technicians.filter { tech ->
                val statusOk = when (statusFilter) {
                    "ONLINE" -> tech.isOnline
                    "VERIFIED" -> tech.isVerified
                    "PENDING_VERIFY" -> !tech.isVerified
                    else -> true
                }
                val catOk = categoryFilter == "ALL" || tech.matchesCategory(categoryFilter)
                val normPhone = PersianDateUtil.toLatinDigits(tech.phoneNumber).filter { it.isDigit() }
                val queryOk = q.isBlank() ||
                    tech.fullName.contains(q, ignoreCase = true) ||
                    tech.companyName.contains(q, ignoreCase = true) ||
                    (digitsQuery.isNotEmpty() && normPhone.contains(digitsQuery)) ||
                    tech.specialtiesPersianLabel().contains(q, ignoreCase = true)
                statusOk && catOk && queryOk
            }
        }
    }

    val displayed = remember(filtered, visibleCount, isDbPaged) {
        if (isDbPaged) filtered else filtered.take(visibleCount)
    }
    val totalFilteredCount = totalFilteredCountOverride ?: filtered.size
    val remainingCount = (totalFilteredCount - displayed.size).coerceAtLeast(0)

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
                .widthIn(max = 560.dp)
                .heightIn(max = 780.dp)
                .testTag("technician_roster_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Engineering, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "شبکه تعمیرکاران متخصص (${PersianDateUtil.formatInt(technicians.size)})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "نمایش ${PersianDateUtil.formatInt(displayed.size)} از ${PersianDateUtil.formatInt(filtered.size)} نتیجه",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "بستن")
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onAddTechnicianClick,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("roster_add_technician_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ثبت تعمیرکار جدید در شبکه", fontWeight = FontWeight.Bold)
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = {
                            searchQuery = it
                            visibleCount = ROSTER_PAGE_SIZE
                        },
                        placeholder = { Text("جستجو: نام، شرکت، تلفن یا تخصص...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = if (searchQuery.isNotBlank()) {
                            {
                                IconButton(
                                    onClick = {
                                        searchQuery = ""
                                        visibleCount = ROSTER_PAGE_SIZE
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
                            .testTag("tech_roster_search_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "ALL" to "همه",
                            "ONLINE" to "آنلاین",
                            "VERIFIED" to "تأییدشده",
                            "PENDING_VERIFY" to "در انتظار تأیید"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = statusFilter == key,
                                onClick = {
                                    statusFilter = key
                                    visibleCount = ROSTER_PAGE_SIZE
                                },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("roster_status_filter_$key")
                            )
                        }
                        listOf(
                            RepairServiceCategory.ELEVATOR to "آسانسور",
                            RepairServiceCategory.HVAC to "موتورخانه",
                            RepairServiceCategory.PLUMBING to "تأسیسات",
                            RepairServiceCategory.ELECTRICAL to "برق",
                            RepairServiceCategory.PARKING_GATE to "جک پارکینگ"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = categoryFilter == key,
                                onClick = {
                                    categoryFilter = if (categoryFilter == key) "ALL" else key
                                    visibleCount = ROSTER_PAGE_SIZE
                                },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("roster_cat_filter_$key")
                            )
                        }
                    }
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )

                LazyColumn(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("tech_roster_lazy_list"),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 12.dp)
                ) {
                    if (displayed.isEmpty()) {
                        item {
                            Text(
                                text = if (technicians.isEmpty()) {
                                    "هنوز تعمیرکاری در سامانه ثبت‌نام نکرده است."
                                } else {
                                    "تعمیرکاری با این جستجو یا فیلتر پیدا نشد."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 16.dp)
                            )
                        }
                    } else {
                        items(displayed, key = { it.id }) { tech ->
                            val (byId, byName) = reviewsByTechKey
                            val techReviews = remember(tech.id, tech.fullName, reviewsByTechKey) {
                                val matched = LinkedHashSet<TechnicianReview>()
                                if (tech.id.isNotBlank()) byId[tech.id]?.let(matched::addAll)
                                val normName = tech.fullName.trim().lowercase(Locale.ROOT)
                                if (normName.isNotEmpty()) byName[normName]?.let(matched::addAll)
                                matched.toList()
                            }
                            RosterTechnicianCard(
                                tech = tech,
                                techReviews = techReviews,
                                allowUserSwitching = allowUserSwitching,
                                onEditTechnicianClick = onEditTechnicianClick,
                                onToggleVerifyTechnician = onToggleVerifyTechnician,
                                onSwitchToTechnicianView = onSwitchToTechnicianView,
                                onViewTechnicianProfile = onViewTechnicianProfile
                            )
                        }
                        if (remainingCount > 0) {
                            item {
                                OutlinedButton(
                                    onClick = { visibleCount += ROSTER_PAGE_SIZE },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("roster_load_more_button")
                                ) {
                                    Text(
                                        text = "نمایش بیشتر (${PersianDateUtil.formatInt(remainingCount)} نفر دیگر)",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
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

@Composable
private fun RosterTechnicianCard(
    tech: TechnicianEntity,
    techReviews: List<TechnicianReview>,
    allowUserSwitching: Boolean,
    onEditTechnicianClick: (TechnicianEntity) -> Unit,
    onToggleVerifyTechnician: (techId: String, verified: Boolean) -> Unit,
    onSwitchToTechnicianView: (techId: String) -> Unit,
    onViewTechnicianProfile: ((TechnicianEntity) -> Unit)?
) {
    val avgRating = if (techReviews.isEmpty()) tech.ratingAverage else techReviews.map { it.rating }.average()
    val avgText = PersianDateUtil.toPersianDigits(String.format(Locale.US, "%.1f", avgRating))
    val governance = LocalDataGovernanceContext.current
    val phoneEval = governance.evaluateTechPhone(technician = tech)

    LiquidGlassCard(
        shape = RoundedCornerShape(16.dp),
        tier = GlassTier.SUBTLE,
        accentTint = if (tech.isVerified) MaterialTheme.colorScheme.primary else null,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("roster_tech_card_${tech.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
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
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (tech.isVerified) {
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = "تأیید صلاحیت‌شده",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (tech.isOnline) StatusSuccessContainer else StatusErrorContainer
                ) {
                    Text(
                        text = if (tech.isOnline) "آنلاین" else "آفلاین",
                        color = if (tech.isOnline) OnStatusSuccessContainer else OnStatusErrorContainer,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = "تخصص‌ها: ${tech.specialtiesPersianLabel()}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(14.dp))
                    Text(
                        text = if (phoneEval.isAllowed) {
                            PersianDateUtil.toPersianDigits(tech.phoneNumber)
                        } else {
                            com.example.data.security.DataAccessPolicyEngine.maskPhoneNumberPersian(tech.phoneNumber)
                        },
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(14.dp), tint = StatusWarning)
                    Text(
                        text = "$avgText (${PersianDateUtil.formatInt(tech.completedJobsCount)} کار)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (techReviews.isNotEmpty()) {
                TechnicianReviewsSummaryCard(
                    reviews = techReviews,
                    fallbackAverage = tech.ratingAverage,
                    completedJobsCount = tech.completedJobsCount
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = { onEditTechnicianClick(tech) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("ویرایش", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = { onToggleVerifyTechnician(tech.id, !tech.isVerified) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text(
                        text = if (tech.isVerified) "تعلیق" else "تأیید",
                        color = if (tech.isVerified) StatusError else StatusSuccess,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                if (allowUserSwitching) {
                    Button(
                        onClick = { onSwitchToTechnicianView(tech.id) },
                        modifier = Modifier
                            .weight(1.2f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("نمای پنل", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            if (onViewTechnicianProfile != null) {
                OutlinedButton(
                    onClick = { onViewTechnicianProfile(tech) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("roster_view_profile_${tech.id}")
                ) {
                    Text(
                        text = "مشاهده رزومه، نظرات و سابقه کاری",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun TechnicianModalDialogsHost(
    state: AppModalDialogsState,
    onStateChange: (AppModalDialogsState) -> Unit,
    viewModel: BuildingViewModel,
    technicians: List<TechnicianEntity>,
    technicianReviews: List<TechnicianReview> = emptyList()
) {
    if (state.showTechnicianRegistrationDialog || state.editingTechnician != null) {
        TechnicianRegistrationDialog(
            editingTechnician = state.editingTechnician,
            onDismiss = {
                onStateChange(
                    state.copy(
                        showTechnicianRegistrationDialog = false,
                        editingTechnician = null
                    )
                )
            },
            onSubmit = { existingId, fullName, phone, company, specialties, isOnline ->
                viewModel.registerOrUpdateTechnician(
                    existingId = existingId,
                    fullName = fullName,
                    phoneNumber = phone,
                    companyName = company,
                    specialties = specialties,
                    isOnline = isOnline
                )
                onStateChange(
                    state.copy(
                        showTechnicianRegistrationDialog = false,
                        editingTechnician = null
                    )
                )
            }
        )
    }

    if (state.showTechnicianRosterDialog) {
        var rosterQuery by remember { mutableStateOf("") }
        var rosterStatus by remember { mutableStateOf("ALL") }
        var rosterCategory by remember { mutableStateOf("ALL") }
        var rosterLimit by remember { mutableIntStateOf(ROSTER_PAGE_SIZE) }
        val pagedTechsFlow = remember(viewModel, rosterQuery, rosterStatus, rosterCategory, rosterLimit) {
            viewModel.searchTechniciansPagedFlow(
                query = rosterQuery,
                statusFilter = rosterStatus,
                category = rosterCategory,
                limit = rosterLimit,
                offset = 0
            )
        }
        val filteredCountFlow = remember(viewModel, rosterQuery, rosterStatus, rosterCategory) {
            viewModel.countTechniciansFilteredFlow(
                query = rosterQuery,
                statusFilter = rosterStatus,
                category = rosterCategory
            )
        }
        val pagedTechnicians by pagedTechsFlow.collectAsStateWithLifecycle(
            initialValue = technicians.take(rosterLimit)
        )
        val totalFilteredCount by filteredCountFlow.collectAsStateWithLifecycle(
            initialValue = technicians.size
        )

        TechnicianRosterDialog(
            technicians = pagedTechnicians,
            reviews = technicianReviews,
            totalFilteredCountOverride = totalFilteredCount,
            onQueryParamsChanged = { q, st, cat, lim ->
                rosterQuery = q
                rosterStatus = st
                rosterCategory = cat
                rosterLimit = lim
            },
            onDismiss = { onStateChange(state.copy(showTechnicianRosterDialog = false)) },
            onAddTechnicianClick = {
                onStateChange(
                    state.copy(
                        showTechnicianRosterDialog = false,
                        showTechnicianRegistrationDialog = true
                    )
                )
            },
            onEditTechnicianClick = { tech ->
                onStateChange(
                    state.copy(
                        showTechnicianRosterDialog = false,
                        editingTechnician = tech
                    )
                )
            },
            onToggleVerifyTechnician = { techId, verified ->
                viewModel.verifyTechnician(techId, verified)
            },
            onSwitchToTechnicianView = { techId ->
                viewModel.selectTechnician(techId)
                viewModel.switchRole(UserRole.TECHNICIAN)
                onStateChange(state.copy(showTechnicianRosterDialog = false))
            },
            onViewTechnicianProfile = { tech ->
                onStateChange(
                    state.copy(
                        showTechnicianRosterDialog = false,
                        viewingTechnicianProfile = tech
                    )
                )
            },
            allowUserSwitching = viewModel.isUserSwitchingAllowed
        )
    }
}
