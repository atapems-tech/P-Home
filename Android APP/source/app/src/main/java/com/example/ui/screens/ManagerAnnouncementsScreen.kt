package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AnnouncementEntity
import com.example.data.model.ServiceOfferEntity
import com.example.data.model.UnitEntity
import com.example.data.repository.AnnouncementExtras
import com.example.data.repository.BuildingPoll
import com.example.data.repository.DirectMessageItem
import com.example.data.repository.DirectMessageThreadSummary
import com.example.data.repository.UnitDebtSplit
import com.example.data.repository.buildAnnouncementShareText
import com.example.ui.components.AnnouncementDeleteConfirmDialog
import com.example.ui.components.AnnouncementReadStatsDialog
import com.example.ui.components.DirectMessagesPanel
import com.example.ui.components.LocalFloatingChromeInsets
import com.example.ui.components.ModernAnnouncementCard
import com.example.ui.components.PollsBoardPanel
import com.example.ui.components.ServiceOffersBulletinBoard
import com.example.ui.components.glassInnerWell
import com.example.ui.theme.OnStatusErrorContainer
import com.example.ui.theme.OnStatusInfoContainer
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusInfoContainer
import com.example.ui.theme.StatusWarningContainer
import com.example.util.AnnouncementCategoryOption
import com.example.util.PersianDateUtil

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ManagerAnnouncementsScreen(
    announcements: List<AnnouncementEntity>,
    onNewAnnouncementClick: () -> Unit,
    onDeleteAnnouncement: (String) -> Unit,
    isReadOnly: Boolean = false,
    buildingName: String = "",
    announcementExtras: Map<String, AnnouncementExtras> = emptyMap(),
    debtSplits: Map<String, UnitDebtSplit> = emptyMap(),
    onEditAnnouncement: (AnnouncementEntity) -> Unit = {},
    onTogglePinAnnouncement: (AnnouncementEntity) -> Unit = {},
    onMarkAnnouncementRead: (AnnouncementEntity) -> Unit = {},
    serviceOffers: List<ServiceOfferEntity> = emptyList(),
    formatCurrency: (Long) -> String = { PersianDateUtil.formatCurrencyToman(it) },
    currentUnitNumber: Int? = null,
    onBookOfferClick: ((ServiceOfferEntity) -> Unit)? = null,
    onToggleOfferActive: ((ServiceOfferEntity, Boolean) -> Unit)? = null,
    onToggleOfferFeatured: ((ServiceOfferEntity, Boolean) -> Unit)? = null,
    onDeleteOfferClick: ((ServiceOfferEntity) -> Unit)? = null,
    initialBoardMode: Int = 0,
    onResendAnnouncementNotification: (AnnouncementEntity) -> Unit = {},
    polls: List<BuildingPoll> = emptyList(),
    currentUnit: UnitEntity? = null,
    units: List<UnitEntity> = emptyList(),
    directMessages: List<DirectMessageItem> = emptyList(),
    threadSummaries: List<DirectMessageThreadSummary> = emptyList(),
    onCreatePollClick: () -> Unit = {},
    onVotePoll: (pollId: String, optionId: String) -> Unit = { _, _ -> },
    onTogglePollClosed: (pollId: String, closed: Boolean) -> Unit = { _, _ -> },
    onDeletePoll: (pollId: String) -> Unit = {},
    onMarkThreadRead: (unitId: String) -> Unit = {},
    onSendDirectMessage: (unitId: String, unitNumber: Int, residentName: String, body: String) -> Unit = { _, _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var boardMode by remember(initialBoardMode) { mutableIntStateOf(initialBoardMode) }
    var searchQuery by remember { mutableStateOf("") }
    var showArchived by remember { mutableStateOf(false) }
    var selectedPriority by remember { mutableStateOf("ALL") }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var pendingDeleteAnnouncement by remember { mutableStateOf<AnnouncementEntity?>(null) }
    var statsAnnouncement by remember { mutableStateOf<AnnouncementEntity?>(null) }

    val todayJalali = remember { PersianDateUtil.currentJalaliDate() }

    val visibleToRole = remember(announcements, announcementExtras, isReadOnly, currentUnit, debtSplits) {
        if (!isReadOnly) announcements
        else announcements.filter { ann ->
            val ext = announcementExtras[ann.id]
            ext == null || ext.matchesUnit(currentUnit, debtSplits)
        }
    }

    val activeAnnouncements = remember(visibleToRole, announcementExtras, todayJalali) {
        visibleToRole.filter { ann -> announcementExtras[ann.id]?.isExpired(todayJalali) != true }
    }
    val archivedAnnouncements = remember(visibleToRole, announcementExtras, todayJalali) {
        visibleToRole.filter { ann -> announcementExtras[ann.id]?.isExpired(todayJalali) == true }
    }

    val filteredAnnouncements = remember(
        activeAnnouncements,
        archivedAnnouncements,
        showArchived,
        selectedPriority,
        selectedCategory,
        searchQuery,
        announcementExtras
    ) {
        val source = if (showArchived) archivedAnnouncements else activeAnnouncements
        val q = searchQuery.trim().lowercase()
        source.filter { ann ->
            val ext = announcementExtras[ann.id]
            val matchesPriority = when (selectedPriority) {
                "URGENT" -> ann.priority.equals("CRITICAL", true) || ann.priority.equals("URGENT", true)
                "IMPORTANT" -> ann.priority.equals("IMPORTANT", true)
                "NORMAL" -> ann.priority.equals("NORMAL", true)
                else -> true
            }
            val matchesCategory = if (selectedCategory == "ALL") true
            else (ext?.categoryCode ?: AnnouncementCategoryOption.GENERAL_NEWS.code) == selectedCategory
            val matchesQuery = if (q.isEmpty()) true else {
                ann.title.lowercase().contains(q) ||
                    ann.content.lowercase().contains(q) ||
                    ann.displayRange.lowercase().contains(q)
            }
            matchesPriority && matchesCategory && matchesQuery
        }.sortedWith(
            compareByDescending<AnnouncementEntity> { announcementExtras[it.id]?.isPinned == true }
                .thenByDescending {
                    when {
                        it.priority.equals("CRITICAL", true) || it.priority.equals("URGENT", true) -> 3
                        it.priority.equals("IMPORTANT", true) -> 2
                        else -> 1
                    }
                }
                .thenByDescending { it.createdTimestamp }
        )
    }

    fun shareAnnouncement(item: AnnouncementEntity) {
        val text = buildAnnouncementShareText(
            buildingName = buildingName,
            announcement = item,
            extras = announcementExtras[item.id]
        )
        runCatching {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(Intent.createChooser(sendIntent, "اشتراک‌گذاری اطلاعیه"))
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 980.dp)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = (28.dp + LocalFloatingChromeInsets.current.bottomPadding).coerceAtLeast(92.dp)),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Modern Pill Tab Bar with Persian digits
            item {
                val activeOffers = serviceOffers.count { it.isAvailable() }
                val activePolls = polls.count { !it.isClosed }
                val unreadChat = if (isReadOnly) {
                    directMessages.count { !it.isReadByResident && (currentUnit == null || it.unitId == currentUnit.id) }
                } else {
                    threadSummaries.sumOf { it.unreadForManager }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ModernBoardTab(
                            label = "اطلاعیه",
                            count = activeAnnouncements.size,
                            icon = Icons.Default.Campaign,
                            selected = boardMode == 0,
                            onClick = { boardMode = 0 },
                            modifier = Modifier.weight(1f).testTag("announcements_tab_manager")
                        )
                        ModernBoardTab(
                            label = "نظرسنجی",
                            count = activePolls,
                            icon = Icons.Default.Poll,
                            selected = boardMode == 2,
                            onClick = { boardMode = 2 },
                            modifier = Modifier.weight(1f).testTag("announcements_tab_polls")
                        )
                        ModernBoardTab(
                            label = "گفتگو",
                            count = unreadChat,
                            icon = Icons.Default.ChatBubbleOutline,
                            selected = boardMode == 3,
                            onClick = { boardMode = 3 },
                            modifier = Modifier.weight(1f).testTag("announcements_tab_messages")
                        )
                        ModernBoardTab(
                            label = "تخفیف",
                            count = activeOffers,
                            icon = Icons.Default.LocalOffer,
                            selected = boardMode == 1,
                            onClick = { boardMode = 1 },
                            modifier = Modifier.weight(1f).testTag("announcements_tab_tech_offers")
                        )
                    }
                }
            }

            when (boardMode) {
                1 -> item {
                    ServiceOffersBulletinBoard(
                        offers = serviceOffers,
                        formatCurrency = formatCurrency,
                        currentUnitNumber = currentUnitNumber,
                        isTechnicianEditor = false,
                        isManagerModerator = !isReadOnly,
                        canBookOffers = true,
                        onBookOfferClick = onBookOfferClick,
                        onToggleActiveClick = onToggleOfferActive,
                        onToggleFeaturedClick = onToggleOfferFeatured,
                        onDeleteOfferClick = onDeleteOfferClick
                    )
                }
                2 -> item {
                    PollsBoardPanel(
                        polls = polls,
                        isManager = !isReadOnly,
                        currentUnitId = currentUnit?.id,
                        onCreatePollClick = onCreatePollClick,
                        onVote = onVotePoll,
                        onToggleClosed = onTogglePollClosed,
                        onDeletePoll = onDeletePoll
                    )
                }
                3 -> item {
                    DirectMessagesPanel(
                        messages = directMessages,
                        threadSummaries = threadSummaries,
                        isManager = !isReadOnly,
                        units = units,
                        currentUnit = currentUnit,
                        onMarkThreadRead = onMarkThreadRead,
                        onSendMessage = onSendDirectMessage
                    )
                }
                else -> {
                    if (!isReadOnly) {
                        item {
                            com.example.ui.components.LiquidGlassCard(
                                shape = RoundedCornerShape(22.dp),
                                tier = com.example.ui.components.GlassTier.CARD,
                                accentTint = MaterialTheme.colorScheme.primary,
                                elevation = 5.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("manager_publish_announcement_banner")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .glassInnerWell(
                                                shape = CircleShape,
                                                accentTint = MaterialTheme.colorScheme.primary
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Campaign,
                                            contentDescription = "اطلاع‌رسانی به ساکنان",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "هاب اطلاع‌رسانی",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "قالب آماده، سنجاق‌کردن و آمار بازدید واحدها",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                        )
                                    }
                                    Button(
                                        onClick = onNewAnnouncementClick,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("btn_announcements_screen_new")
                                    ) {
                                        Text("خبر جدید", fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }

                    // Search + Archive Toggle + Filters
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("جستجو در عنوان یا متن اطلاعیه...") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "جستجو") },
                                trailingIcon = if (searchQuery.isNotBlank()) {
                                    {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            Icon(Icons.Default.Close, contentDescription = "پاک کردن جستجو")
                                        }
                                    }
                                } else null,
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("announcement_search_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = !showArchived,
                                    onClick = { showArchived = false },
                                    label = { Text("فعال (${PersianDateUtil.formatInt(activeAnnouncements.size)})", fontSize = 12.sp) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("filter_announcement_active")
                                )
                                FilterChip(
                                    selected = showArchived,
                                    onClick = { showArchived = true },
                                    leadingIcon = { Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text("بایگانی (${PersianDateUtil.formatInt(archivedAnnouncements.size)})", fontSize = 12.sp) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("filter_announcement_archived")
                                )
                            }

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                items(
                                    listOf("ALL" to "همه", "URGENT" to "فوری", "IMPORTANT" to "مهم", "NORMAL" to "عادی"),
                                    key = { "prio_${it.first}" }
                                ) { (key, label) ->
                                    FilterChip(
                                        selected = selectedPriority == key,
                                        onClick = { selectedPriority = key },
                                        label = { Text(label, fontSize = 11.sp) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("filter_announcement_$key")
                                    )
                                }
                                item(key = "cat_divider") {
                                    Text(
                                        text = "|",
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                        modifier = Modifier.padding(horizontal = 2.dp)
                                    )
                                }
                                items(AnnouncementCategoryOption.entries, key = { "cat_${it.code}" }) { cat ->
                                    FilterChip(
                                        selected = selectedCategory == cat.code,
                                        onClick = {
                                            selectedCategory = if (selectedCategory == cat.code) "ALL" else cat.code
                                        },
                                        label = { Text(cat.persianLabel, fontSize = 11.sp) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("filter_announcement_cat_${cat.code}")
                                    )
                                }
                            }
                        }
                    }

                    if (filteredAnnouncements.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (showArchived) Icons.Default.Archive else Icons.Default.Campaign,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text(
                                        text = when {
                                            showArchived -> "اطلاعیه‌ای در بایگانی وجود ندارد."
                                            searchQuery.isNotBlank() || selectedPriority != "ALL" || selectedCategory != "ALL" -> "اطلاعیه‌ای مطابق جستجو یا فیلتر انتخابی یافت نشد."
                                            isReadOnly -> "هنوز اطلاعیه‌ای برای واحد شما منتشر نشده است."
                                            else -> "هنوز اطلاعیه‌ای ثبت نشده است. با دکمه + اولین اطلاعیه را منتشر کنید."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(filteredAnnouncements, key = { it.id }) { item ->
                            val ext = announcementExtras[item.id]
                            val matchingUnits = remember(units, ext, debtSplits) {
                                units.filter { ext == null || ext.matchesUnit(it, debtSplits) }
                            }
                            ModernAnnouncementCard(
                                announcement = item,
                                extras = ext,
                                isReadOnly = isReadOnly,
                                isExpired = ext?.isExpired(todayJalali) == true,
                                matchingUnits = matchingUnits,
                                currentUnitId = currentUnit?.id,
                                onEditClick = { onEditAnnouncement(item) },
                                onTogglePinClick = { onTogglePinAnnouncement(item) },
                                onResendNotificationClick = { onResendAnnouncementNotification(item) },
                                onShareClick = { shareAnnouncement(item) },
                                onDeleteRequest = { pendingDeleteAnnouncement = item },
                                onOpenReadStatsClick = { statsAnnouncement = item },
                                onMarkAsReadClick = { onMarkAnnouncementRead(item) }
                            )
                        }
                    }
                }
            }
        }

        if (!isReadOnly && boardMode == 0) {
            FloatingActionButton(
                onClick = onNewAnnouncementClick,
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        start = 16.dp,
                        end = 20.dp,
                        top = 16.dp,
                        bottom = (LocalFloatingChromeInsets.current.bottomPadding + 12.dp).coerceAtLeast(24.dp)
                    )
                    .testTag("fab_new_announcement")
            ) {
                Icon(Icons.Default.Add, contentDescription = "انتشار اطلاعیه جدید")
            }
        }
    }

    pendingDeleteAnnouncement?.let { target ->
        AnnouncementDeleteConfirmDialog(
            announcement = target,
            onDismiss = { pendingDeleteAnnouncement = null },
            onConfirmDelete = {
                onDeleteAnnouncement(target.id)
                pendingDeleteAnnouncement = null
            }
        )
    }

    statsAnnouncement?.let { target ->
        val ext = announcementExtras[target.id]
        val targetUnits = units.filter { ext == null || ext.matchesUnit(it, debtSplits) }
        AnnouncementReadStatsDialog(
            announcement = target,
            extras = ext,
            matchingUnits = targetUnits,
            debtSplits = debtSplits,
            onDismiss = { statsAnnouncement = null }
        )
    }
}

@Composable
private fun ModernBoardTab(
    label: String,
    count: Int,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent,
        tonalElevation = if (selected) 2.dp else 0.dp,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (count > 0) "$label (${PersianDateUtil.formatInt(count)})" else label,
                fontSize = 10.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PriorityBadge(priority: String) {
    val isUrgent = priority.equals("URGENT", true) || priority.equals("CRITICAL", true)
    val isImportant = priority.equals("IMPORTANT", true)
    val bgColor = when {
        isUrgent -> StatusErrorContainer
        isImportant -> StatusWarningContainer
        else -> StatusInfoContainer
    }
    val textColor = when {
        isUrgent -> OnStatusErrorContainer
        isImportant -> OnStatusWarningContainer
        else -> OnStatusInfoContainer
    }
    val label = when {
        isUrgent -> "فوری"
        isImportant -> "مهم"
        else -> "عمومی"
    }

    Surface(shape = RoundedCornerShape(8.dp), color = bgColor) {
        Text(
            text = label,
            color = textColor,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
