package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderScope
import com.example.data.model.RepairOrderStatus
import com.example.data.model.RepairServiceCategory
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.util.PersianDateUtil
import com.example.util.TicketingIntelligenceEngine

private const val REPAIR_ORDERS_PAGE_SIZE = 25

@Composable
fun RepairOrdersBoard(
    orders: List<RepairOrderEntity>,
    isManagerMode: Boolean,
    formatCurrency: (Long) -> String,
    techniciansCount: Int = 0,
    postedExpenseOrderIds: Set<String> = emptySet(),
    onOpenTechnicianRosterClick: (() -> Unit)? = null,
    onCreateOrderClick: () -> Unit,
    onOrderActionClick: (RepairOrderEntity) -> Unit,
    onAddWarrantyForOrderClick: ((RepairOrderEntity) -> Unit)? = null,
    onRateTechnicianForOrderClick: ((RepairOrderEntity) -> Unit)? = null,
    onOpenTechnicianByOrderClick: ((RepairOrderEntity) -> Unit)? = null,
    onOpenSuperappCatalog: (() -> Unit)? = null,
    onRepeatOrderClick: ((RepairOrderEntity) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var filterKey by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var visibleCount by remember(filterKey, searchQuery) { mutableIntStateOf(REPAIR_ORDERS_PAGE_SIZE) }
    val governance = LocalDataGovernanceContext.current
    val unreadOrdersCount = remember(orders, governance.orderUnreadCounts) {
        orders.count { governance.unreadCountForOrder(it.id) > 0 }
    }
    val awaitingReplyCount = remember(orders, governance.orderLastSenderRoles, governance.role) {
        orders.count { governance.isOrderAwaitingReply(it.id) }
    }

    val filteredOrders = remember(orders, filterKey, searchQuery, governance.orderUnreadCounts, governance.orderLastSenderRoles, governance.role) {
        val q = searchQuery.trim()
        orders.filter { order ->
            val matchesStatus = when (filterKey) {
                "UNREAD" -> governance.unreadCountForOrder(order.id) > 0
                "AWAITING" -> governance.isOrderAwaitingReply(order.id)
                "OPEN" -> order.status in listOf(RepairOrderStatus.REQUESTED, RepairOrderStatus.QUOTED)
                "ACTIVE" -> order.status in listOf(RepairOrderStatus.APPROVED, RepairOrderStatus.DISPATCHED, RepairOrderStatus.IN_PROGRESS)
                "DONE" -> order.status in listOf(RepairOrderStatus.COMPLETED, RepairOrderStatus.PAID)
                "CANCELLED" -> order.status == RepairOrderStatus.CANCELLED
                else -> true
            }
            val matchesSearch = q.isBlank() ||
                order.title.contains(q, ignoreCase = true) ||
                order.orderCode.contains(q, ignoreCase = true) ||
                order.technicianName.contains(q, ignoreCase = true) ||
                order.description.contains(q, ignoreCase = true) ||
                order.unitNumber.toString().contains(q)
            matchesStatus && matchesSearch
        }
    }

    val displayedOrders = remember(filteredOrders, visibleCount) {
        filteredOrders.take(visibleCount)
    }
    val remainingCount = (filteredOrders.size - displayedOrders.size).coerceAtLeast(0)

    var selectedOrderId by remember(filteredOrders) { mutableStateOf(filteredOrders.firstOrNull()?.id) }
    val selectedOrder = filteredOrders.find { it.id == selectedOrderId } ?: filteredOrders.firstOrNull()

    val openCount = orders.count {
        it.status !in listOf(RepairOrderStatus.COMPLETED, RepairOrderStatus.PAID, RepairOrderStatus.CANCELLED)
    }
    val awaitingQuoteApproval = orders.count { it.status == RepairOrderStatus.QUOTED }
    val totalOrderCost = orders
        .filter { it.status != RepairOrderStatus.CANCELLED }
        .sumOf { if (it.finalCost > 0) it.finalCost else it.estimatedCost }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 720.dp

        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RepairKpiCard("سفارش‌های باز", "${PersianDateUtil.formatInt(openCount)} مورد", StatusInfo, Modifier.weight(1f))
                RepairKpiCard("انتظار تأیید هزینه", "${PersianDateUtil.formatInt(awaitingQuoteApproval)} مورد", StatusWarning, Modifier.weight(1f))
                RepairKpiCard("برآورد / هزینه کل", formatCurrency(totalOrderCost), StatusSuccess, Modifier.weight(1.2f))
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onCreateOrderClick,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .heightIn(min = 48.dp)
                        .testTag("create_repair_order_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ثبت سفارش تعمیر جدید", fontWeight = FontWeight.Bold)
                }
                if (isManagerMode && onOpenTechnicianRosterClick != null) {
                    OutlinedButton(
                        onClick = onOpenTechnicianRosterClick,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("open_technician_roster_button")
                    ) {
                        Icon(Icons.Default.Engineering, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("تعمیرکاران (${PersianDateUtil.formatInt(techniciansCount)})", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }

            if (onOpenSuperappCatalog != null) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onOpenSuperappCatalog,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("repair_board_open_superapp_catalog")
                ) {
                    Icon(Icons.Default.Handyman, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("کاتالوگ خدمات و آچار فرانسه (تخفیف چندخدمتی)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("جستجو در کد سفارش، عنوان، تکنسین یا واحد...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = if (searchQuery.isNotBlank()) {
                    {
                        IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "پاک کردن جستجو")
                        }
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("repair_orders_search_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                buildList {
                    add("ALL" to "همه (${PersianDateUtil.formatInt(orders.size)})")
                    add("UNREAD" to if (unreadOrdersCount > 0) "پیام جدید (${PersianDateUtil.formatInt(unreadOrdersCount)})" else "پیام جدید")
                    add("AWAITING" to if (awaitingReplyCount > 0) "در انتظار پاسخ (${PersianDateUtil.formatInt(awaitingReplyCount)})" else "در انتظار پاسخ")
                    add("OPEN" to "جدید و برآورد")
                    add("ACTIVE" to "تأیید و اعزام")
                    add("DONE" to "تکمیل و تسویه")
                    add("CANCELLED" to "لغوشده")
                }.forEach { (key, label) ->
                    FilterChip(
                        selected = filterKey == key,
                        onClick = { filterKey = key },
                        label = { Text(label) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("filter_orders_$key")
                    )
                }
            }

            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    RepairOrdersListColumn(
                        orders = displayedOrders,
                        remainingCount = remainingCount,
                        onLoadMore = { visibleCount += REPAIR_ORDERS_PAGE_SIZE },
                        selectedOrderId = selectedOrder?.id,
                        isManagerMode = isManagerMode,
                        postedExpenseOrderIds = postedExpenseOrderIds,
                        formatCurrency = formatCurrency,
                        onSelectOrder = { selectedOrderId = it.id },
                        onOrderActionClick = onOrderActionClick,
                        onAddWarrantyForOrderClick = onAddWarrantyForOrderClick,
                        onRateTechnicianForOrderClick = onRateTechnicianForOrderClick,
                        onOpenTechnicianByOrderClick = onOpenTechnicianByOrderClick,
                        onRepeatOrderClick = onRepeatOrderClick,
                        modifier = Modifier
                            .weight(1.1f)
                            .fillMaxHeight()
                    )
                    RepairOrderDetailPane(
                        order = selectedOrder,
                        isManagerMode = isManagerMode,
                        formatCurrency = formatCurrency,
                        onOrderActionClick = onOrderActionClick,
                        onRepeatOrderClick = onRepeatOrderClick,
                        modifier = Modifier
                            .weight(1f)
                            .padding(top = 4.dp)
                    )
                }
            } else {
                RepairOrdersListColumn(
                    orders = displayedOrders,
                    remainingCount = remainingCount,
                    onLoadMore = { visibleCount += REPAIR_ORDERS_PAGE_SIZE },
                    selectedOrderId = null,
                    isManagerMode = isManagerMode,
                    postedExpenseOrderIds = postedExpenseOrderIds,
                    formatCurrency = formatCurrency,
                    onSelectOrder = onOrderActionClick,
                    onOrderActionClick = onOrderActionClick,
                    onAddWarrantyForOrderClick = onAddWarrantyForOrderClick,
                    onRateTechnicianForOrderClick = onRateTechnicianForOrderClick,
                    onOpenTechnicianByOrderClick = onOpenTechnicianByOrderClick,
                    onRepeatOrderClick = onRepeatOrderClick,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun RepairOrdersListColumn(
    orders: List<RepairOrderEntity>,
    remainingCount: Int = 0,
    onLoadMore: () -> Unit = {},
    selectedOrderId: String?,
    isManagerMode: Boolean,
    postedExpenseOrderIds: Set<String> = emptySet(),
    formatCurrency: (Long) -> String,
    onSelectOrder: (RepairOrderEntity) -> Unit,
    onOrderActionClick: (RepairOrderEntity) -> Unit,
    onAddWarrantyForOrderClick: ((RepairOrderEntity) -> Unit)? = null,
    onRateTechnicianForOrderClick: ((RepairOrderEntity) -> Unit)? = null,
    onOpenTechnicianByOrderClick: ((RepairOrderEntity) -> Unit)? = null,
    onRepeatOrderClick: ((RepairOrderEntity) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(top = 4.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (orders.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.empty_repair_orders_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 20.dp)
                )
            }
        } else {
            items(orders, key = { it.id }) { order ->
                val isSelected = order.id == selectedOrderId
                LiquidGlassCard(
                    shape = RoundedCornerShape(20.dp),
                    tier = GlassTier.CARD,
                    accentTint = if (isSelected) MaterialTheme.colorScheme.primary else null,
                    elevation = if (isSelected) 7.dp else 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("repair_order_card_${order.orderCode}")
                        .clickable { onSelectOrder(order) }
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                Icon(
                                    imageVector = repairServiceCategoryIcon(order.serviceCategory),
                                    contentDescription = RepairServiceCategory.persianLabel(order.serviceCategory),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${order.orderCode} • ${order.title}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val governance = LocalDataGovernanceContext.current
                                val unreadCount = governance.unreadCountForOrder(order.id)
                                if (unreadCount > 0) {
                                    UnreadChatBadge(
                                        count = unreadCount,
                                        modifier = Modifier.testTag("order_unread_badge_${order.orderCode}")
                                    )
                                } else if (governance.isOrderAwaitingReply(order.id)) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = StatusWarning.copy(alpha = 0.16f),
                                        modifier = Modifier.testTag("order_awaiting_reply_${order.orderCode}")
                                    ) {
                                        Text(
                                            text = "در انتظار پاسخ",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = StatusWarning,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                RepairOrderStatusBadge(order.status)
                            }
                        }

                        RepairOrderStatusTimeline(status = order.status)

                        SuperappOrderBadgesRow(order = order)

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            RepairUrgencyBadge(order.urgency)
                            SlaEvaluationBadge(sla = TicketingIntelligenceEngine.evaluateRepairOrderSla(order))
                            Text(
                                text = "${RepairOrderScope.persianLabel(order.scope)} • واحد ${PersianDateUtil.formatInt(order.unitNumber)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        if (order.description.isNotBlank()) {
                            Text(
                                text = order.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(order.preferredTimeSlot, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            val displayCost = if (order.finalCost > 0) order.finalCost else order.estimatedCost
                            if (displayCost > 0) {
                                Text(
                                    text = formatCurrency(displayCost),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (order.isPaidFromFund) StatusSuccess else MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        if (order.technicianName.isNotBlank()) {
                            val canOpenProfile = onOpenTechnicianByOrderClick != null
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (canOpenProfile) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                else androidx.compose.ui.graphics.Color.Transparent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (canOpenProfile) {
                                            Modifier
                                                .heightIn(min = 36.dp)
                                                .clickable { onOpenTechnicianByOrderClick?.invoke(order) }
                                                .testTag("order_open_tech_profile_${order.orderCode}")
                                        } else Modifier
                                    )
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(horizontal = if (canOpenProfile) 8.dp else 0.dp, vertical = 4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Engineering, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                                        Text(
                                            text = "تکنسین: ${order.technicianName} (${order.scheduledDate.ifBlank { "هماهنگ‌شده" }})",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                    if (canOpenProfile) {
                                        Text(
                                            text = "رزومه و نظرات",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (order.isPaidFromFund || order.id in postedExpenseOrderIds) {
                                    Surface(color = StatusSuccessContainer, shape = RoundedCornerShape(6.dp)) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(12.dp), tint = StatusSuccess)
                                            Text(
                                                if (order.id in postedExpenseOrderIds) "ثبت خودکار در دفتر مالی" else "ثبت در صندوق",
                                                fontSize = 10.sp,
                                                color = OnStatusSuccessContainer,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                if (order.residentRating > 0) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(14.dp), tint = StatusWarning)
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text("${PersianDateUtil.formatInt(order.residentRating)}/۵", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = { onOrderActionClick(order) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("repair_order_action_${order.orderCode}")
                            ) {
                                Text(
                                    text = when {
                                        isManagerMode -> "مدیریت / اعزام / تسویه"
                                        order.status == RepairOrderStatus.QUOTED -> "بررسی و تأیید هزینه"
                                        order.status in listOf(RepairOrderStatus.COMPLETED, RepairOrderStatus.PAID) -> "جزئیات و امتیاز"
                                        else -> "پیگیری وضعیت"
                                    },
                                    fontSize = 11.sp
                                )
                            }
                        }

                        if (order.status in listOf(RepairOrderStatus.COMPLETED, RepairOrderStatus.PAID) &&
                            (onAddWarrantyForOrderClick != null || onRateTechnicianForOrderClick != null)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isManagerMode && onAddWarrantyForOrderClick != null) {
                                    OutlinedButton(
                                        onClick = { onAddWarrantyForOrderClick(order) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("order_add_warranty_${order.orderCode}")
                                    ) {
                                        Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("ثبت گارانتی قطعه", fontSize = 11.sp)
                                    }
                                }
                                if (onRateTechnicianForOrderClick != null && order.technicianName.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = { onRateTechnicianForOrderClick(order) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("order_rate_tech_${order.orderCode}")
                                    ) {
                                        Icon(Icons.Default.RateReview, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("امتیاز و نظر", fontSize = 11.sp)
                                    }
                                }
                            }
                        }

                        if (order.status in listOf(RepairOrderStatus.COMPLETED, RepairOrderStatus.PAID, RepairOrderStatus.CANCELLED) &&
                            onRepeatOrderClick != null
                        ) {
                            OutlinedButton(
                                onClick = { onRepeatOrderClick(order) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("repeat_order_button_${order.orderCode}")
                            ) {
                                Icon(Icons.Default.Repeat, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("تکرار سفارش با یک لمس", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            if (remainingCount > 0) {
                item(key = "repair_orders_load_more") {
                    OutlinedButton(
                        onClick = onLoadMore,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("repair_orders_load_more_button")
                    ) {
                        Text(
                            text = "نمایش بیشتر (${PersianDateUtil.formatInt(remainingCount)} سفارش دیگر)",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RepairOrderDetailPane(
    order: RepairOrderEntity?,
    isManagerMode: Boolean,
    formatCurrency: (Long) -> String,
    onOrderActionClick: (RepairOrderEntity) -> Unit,
    onRepeatOrderClick: ((RepairOrderEntity) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier.fillMaxWidth()
    ) {
        if (order == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.empty_repair_orders_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${order.orderCode} • ${order.title}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val governance = LocalDataGovernanceContext.current
                        val unreadCount = governance.unreadCountForOrder(order.id)
                        if (unreadCount > 0) {
                            UnreadChatBadge(
                                count = unreadCount,
                                modifier = Modifier.testTag("detail_order_unread_badge_${order.orderCode}")
                            )
                        } else if (governance.isOrderAwaitingReply(order.id)) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = StatusWarning.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "در انتظار پاسخ",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = StatusWarning,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        RepairOrderStatusBadge(order.status)
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                RepairOrderStepper(order.status)
                SuperappOrderBadgesRow(order = order)
                SlaEvaluationBadge(sla = TicketingIntelligenceEngine.evaluateRepairOrderSla(order))
                Text(
                    text = "${RepairServiceCategory.persianLabel(order.serviceCategory)} • ${RepairOrderScope.persianLabel(order.scope)} • واحد ${order.unitNumber}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                if (order.description.isNotBlank()) {
                    Text(order.description, style = MaterialTheme.typography.bodyMedium)
                }
                if (order.vendorCompany.isNotBlank() || order.technicianName.isNotBlank()) {
                    Text(
                        text = "پیمانکار: ${order.vendorCompany.ifBlank { "-" }} | تکنسین: ${order.technicianName.ifBlank { "-" }}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (order.estimatedCost > 0 || order.finalCost > 0) {
                    Text(
                        text = "برآورد: ${formatCurrency(order.estimatedCost)} | هزینه نهایی: ${formatCurrency(order.finalCost)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Button(
                    onClick = { onOrderActionClick(order) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(if (isManagerMode) "مدیریت کامل سفارش تعمیر" else "مشاهده و اقدام روی سفارش", fontWeight = FontWeight.Bold)
                }
                if (order.status in listOf(RepairOrderStatus.COMPLETED, RepairOrderStatus.PAID, RepairOrderStatus.CANCELLED) &&
                    onRepeatOrderClick != null
                ) {
                    OutlinedButton(
                        onClick = { onRepeatOrderClick(order) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("detail_repeat_order_button_${order.orderCode}")
                    ) {
                        Icon(Icons.Default.Repeat, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("تکرار سفارش با یک لمس", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
