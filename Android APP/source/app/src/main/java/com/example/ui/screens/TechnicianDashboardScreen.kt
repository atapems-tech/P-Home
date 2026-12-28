package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderStatus
import com.example.data.model.RepairServiceCategory
import com.example.data.model.RepairUrgency
import com.example.data.model.ScheduledServiceEntity
import com.example.data.model.ServiceOfferEntity
import com.example.data.model.TechnicianEntity
import com.example.data.model.TechnicianNotificationEntity
import com.example.data.repository.RepairJobPhotoSet
import com.example.data.repository.TechnicianResumeProfile
import com.example.data.repository.TechnicianReview
import com.example.ui.components.BuildingNavigationGuidanceCard
import com.example.ui.components.EmptyTechnicianStateCard
import com.example.ui.components.LiquidGlassAnimatedText
import com.example.ui.components.LiquidGlassFilterChip
import com.example.ui.components.LiquidGlassStatusPulseDot
import com.example.ui.components.LocalDataGovernanceContext
import com.example.ui.components.LocalFloatingChromeInsets
import com.example.ui.components.NavigationAppsChooserDialog
import com.example.ui.components.PresenceMapBannerCard
import com.example.ui.components.ServiceOffersBulletinBoard
import com.example.ui.components.TechnicianActiveJobCard
import com.example.ui.components.TechnicianAssignedServicesCard
import com.example.ui.components.TechnicianCompleteInvoiceDialog
import com.example.ui.components.TechnicianEarningsStatementCard
import com.example.ui.components.TechnicianLiveOfferCard
import com.example.ui.components.TechnicianOfferHistoryRow
import com.example.ui.components.TechnicianQuickSummaryStrip
import com.example.ui.components.TechnicianReviewsSummaryCard
import com.example.ui.components.TechnicianSelfResumeCard
import com.example.ui.components.TechnicianShiftBannerCard
import com.example.ui.components.glassInnerWell
import com.example.ui.components.liquidCardEntrance
import com.example.ui.components.matchesTechnicianOrder
import com.example.ui.components.matchesTechnicianService
import com.example.ui.viewmodel.PresenceMapSnapshot
import com.example.ui.viewmodel.TechnicianTab
import com.example.util.DeviceGeoPoint
import com.example.util.DeviceLocationTracker
import com.example.util.PersianDateUtil
import com.example.util.RepairNotificationHelper
import com.example.util.ScheduledServiceStatus
import com.example.util.TechnicianEarningsAnalytics
import com.example.util.TechnicianEarningsPeriod
import com.example.util.TicketingIntelligenceEngine

@Composable
fun TechnicianDashboardScreen(
    technicians: List<TechnicianEntity>,
    currentTechnician: TechnicianEntity?,
    pendingOffers: List<TechnicianNotificationEntity>,
    allNotifications: List<TechnicianNotificationEntity>,
    activeOrders: List<RepairOrderEntity>,
    allRepairOrders: List<RepairOrderEntity>,
    selectedTab: TechnicianTab,
    formatCurrency: (Long) -> String,
    onSelectTechnician: (String) -> Unit,
    onToggleOnline: (techId: String, isOnline: Boolean) -> Unit,
    onOpenRegisterDialog: () -> Unit,
    onOpenEditProfileDialog: (TechnicianEntity) -> Unit,
    onAcceptOffer: (offer: TechnicianNotificationEntity, techId: String, etaSlot: String) -> Unit,
    onDeclineOffer: (offerId: String, techId: String) -> Unit,
    onStartOrderWork: (RepairOrderEntity) -> Unit,
    onCompleteOrder: (orderId: String, techId: String, finalCost: Long, partsSummary: String, note: String) -> Unit,
    onSendTestNotification: (RepairOrderEntity, TechnicianEntity) -> Unit,
    presenceMapSnapshot: PresenceMapSnapshot? = null,
    onOpenPresenceMap: () -> Unit = {},
    allowUserSwitching: Boolean = BuildConfig.DEBUG,
    serviceOffers: List<ServiceOfferEntity> = emptyList(),
    onCreateOfferClick: () -> Unit = {},
    onEditOfferClick: (ServiceOfferEntity) -> Unit = {},
    onToggleOfferActiveClick: (ServiceOfferEntity, Boolean) -> Unit = { _, _ -> },
    onDeleteOfferClick: (ServiceOfferEntity) -> Unit = {},
    buildingName: String = "",
    buildingAddress: String = "",
    buildingLat: Double? = null,
    buildingLng: Double? = null,
    deviceLocation: DeviceGeoPoint? = null,
    isLiveGpsSharingEnabled: Boolean = true,
    onToggleLiveGpsSharing: (Boolean) -> Unit = {},
    onLiveDeviceLocation: (DeviceGeoPoint) -> Unit = {},
    technicianReviews: List<TechnicianReview> = emptyList(),
    scheduledServices: List<ScheduledServiceEntity> = emptyList(),
    serviceReminderDaysBefore: Int = 7,
    technicianResumes: Map<String, TechnicianResumeProfile> = emptyMap(),
    jobPhotos: Map<String, RepairJobPhotoSet> = emptyMap(),
    onSaveJobPhoto: ((orderId: String, isBefore: Boolean, uriString: String) -> Unit)? = null,
    onOpenEditResumeDialog: ((TechnicianEntity) -> Unit)? = null,
    onAddWarrantyForOrderClick: ((RepairOrderEntity) -> Unit)? = null,
    onOpenProfileTab: (() -> Unit)? = null,
    offlineQueueCount: Int = 0,
    activeSyncError: String? = null,
    isRetryingQueue: Boolean = false,
    onRetryOfflineQueue: (() -> Unit)? = null,
    onFeedbackMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasNotificationPermission by remember {
        mutableStateOf(RepairNotificationHelper.hasNotificationPermission(context))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted || RepairNotificationHelper.hasNotificationPermission(context)
    }

    var hasLocationPermission by remember {
        mutableStateOf(DeviceLocationTracker.hasLocationPermission(context))
    }
    var isLocationEnabled by remember {
        mutableStateOf(DeviceLocationTracker.isLocationEnabled(context))
    }
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result.values.any { it } || DeviceLocationTracker.hasLocationPermission(context)
        hasLocationPermission = granted
        isLocationEnabled = DeviceLocationTracker.isLocationEnabled(context)
        if (granted) {
            onToggleLiveGpsSharing(true)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasLocationPermission = DeviceLocationTracker.hasLocationPermission(context)
                isLocationEnabled = DeviceLocationTracker.isLocationEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val isTechOnline = currentTechnician?.isOnline == true
    DisposableEffect(currentTechnician?.id, isTechOnline, isLiveGpsSharingEnabled, hasLocationPermission, isLocationEnabled) {
        if (isTechOnline && isLiveGpsSharingEnabled && hasLocationPermission && isLocationEnabled) {
            val stopUpdates = DeviceLocationTracker.startLocationUpdates(context) { point ->
                onLiveDeviceLocation(point)
            }
            onDispose { stopUpdates() }
        } else {
            onDispose { }
        }
    }

    var completingOrder by remember { mutableStateOf<RepairOrderEntity?>(null) }
    var showNavigationChooser by remember { mutableStateOf(false) }
    var activeJobFilter by remember { mutableStateOf("ALL") }
    var pendingProfileSection by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val governance = LocalDataGovernanceContext.current

    val resolvedBuildingName = buildingName.ifBlank { presenceMapSnapshot?.buildingName ?: "ساختمان" }
    val resolvedBuildingAddress = buildingAddress.ifBlank { presenceMapSnapshot?.buildingAddress.orEmpty() }
    val resolvedBuildingLat = buildingLat ?: presenceMapSnapshot?.buildingLat
    val resolvedBuildingLng = buildingLng ?: presenceMapSnapshot?.buildingLng
    val hasBuildingCoords = resolvedBuildingLat != null && resolvedBuildingLng != null

    val ordersById = remember(allRepairOrders) {
        allRepairOrders.associateBy { it.id }
    }
    val myReviews = remember(technicianReviews, currentTechnician?.id, currentTechnician?.fullName) {
        if (currentTechnician == null) emptyList()
        else technicianReviews.filter {
            (currentTechnician.id.isNotBlank() && it.technicianId == currentTechnician.id) ||
                it.technicianName.equals(currentTechnician.fullName, ignoreCase = true)
        }
    }
    val myAvgRating = remember(myReviews, currentTechnician?.ratingAverage) {
        if (myReviews.isEmpty()) currentTechnician?.ratingAverage ?: 5.0 else myReviews.map { it.rating }.average()
    }
    val assignedServices = remember(scheduledServices, currentTechnician) {
        if (currentTechnician == null) emptyList()
        else scheduledServices.filter { svc ->
            matchesTechnicianService(currentTechnician, svc) || currentTechnician.matchesCategory(svc.serviceCategory)
        }
    }
    val dueAssignedServicesCount = remember(assignedServices, serviceReminderDaysBefore) {
        assignedServices.count {
            val st = TicketingIntelligenceEngine.evaluateScheduledServiceStatus(it, dueSoonDays = serviceReminderDaysBefore)
            st == ScheduledServiceStatus.OVERDUE || st == ScheduledServiceStatus.DUE_SOON
        }
    }
    val monthlySummary = remember(currentTechnician, allRepairOrders) {
        currentTechnician?.let {
            TechnicianEarningsAnalytics.computeSummary(it, allRepairOrders, TechnicianEarningsPeriod.THIS_MONTH)
        }
    }

    LaunchedEffect(selectedTab, pendingProfileSection) {
        if (selectedTab == TechnicianTab.PROFILE && pendingProfileSection != null) {
            val section = pendingProfileSection
            pendingProfileSection = null
            val targetKey = when (section) {
                "EARNINGS" -> "tech_profile_earnings_section"
                "SERVICES" -> "tech_profile_services_section"
                else -> "tech_profile_main_section"
            }
            val index = listState.layoutInfo.totalItemsCount
            if (index > 0) {
                // Find logical offset matching fixed header items before PROFILE items
                val headerItems = buildList {
                    if (allowUserSwitching) add("switcher")
                    if (currentTechnician != null) add("shift")
                    if (presenceMapSnapshot != null) add("map")
                    if (currentTechnician != null && currentTechnician.isOnline) add("gps")
                    if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add("notif")
                }.size
                val targetIndex = when (targetKey) {
                    "tech_profile_earnings_section" -> headerItems + (if (onOpenEditResumeDialog != null) 2 else 1)
                    "tech_profile_services_section" -> headerItems + (if (onOpenEditResumeDialog != null) 3 else 2)
                    else -> headerItems
                }.coerceAtMost((listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0))
                listState.animateScrollToItem(targetIndex)
            }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 840.dp)
            .testTag("technician_dashboard_screen"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 10.dp,
            bottom = (28.dp + LocalFloatingChromeInsets.current.bottomPadding).coerceAtLeast(92.dp)
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Active Technician Profile Switcher (Development Only — capped for scalability)
        if (allowUserSwitching) {
            item {
                val maxSwitcherChips = 12
                val switcherTechs = remember(technicians, currentTechnician?.id) {
                    val prioritized = buildList {
                        currentTechnician?.let(::add)
                        technicians.forEach { tech ->
                            if (tech.id != currentTechnician?.id) add(tech)
                        }
                    }
                    prioritized.take(maxSwitcherChips)
                }
                val hiddenTechsCount = (technicians.size - switcherTechs.size).coerceAtLeast(0)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    switcherTechs.forEach { tech ->
                        FilterChip(
                            selected = tech.id == currentTechnician?.id,
                            onClick = { onSelectTechnician(tech.id) },
                            label = {
                                Text(
                                    text = "${tech.fullName} (${if (tech.isOnline) "آنلاین" else "آفلاین"})",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("tech_switcher_${tech.id}")
                        )
                    }
                    if (hiddenTechsCount > 0) {
                        Text(
                            text = "+${PersianDateUtil.formatInt(hiddenTechsCount)} نفر دیگر",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenRegisterDialog,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("tech_dash_register_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("ثبت تعمیرکار جدید")
                    }
                }
            }
        }

        // Snapp-style Shift Banner & Specialty Card
        if (currentTechnician != null) {
            item {
                TechnicianShiftBannerCard(
                    technician = currentTechnician,
                    pendingOffersCount = pendingOffers.size,
                    activeJobsCount = activeOrders.count {
                        it.status !in setOf(RepairOrderStatus.COMPLETED, RepairOrderStatus.PAID, RepairOrderStatus.CANCELLED)
                    },
                    onToggleOnline = { onToggleOnline(currentTechnician.id, it) },
                    onEditProfile = { onOpenEditProfileDialog(currentTechnician) },
                    ratingAverageOverride = myAvgRating,
                    modifier = Modifier.liquidCardEntrance(index = 0)
                )
            }
            if (selectedTab == TechnicianTab.OFFERS) {
                item {
                    TechnicianQuickSummaryStrip(
                        monthlyEarningsLabel = formatCurrency(monthlySummary?.totalAmount ?: 0L),
                        assignedServicesCount = assignedServices.size,
                        dueServicesCount = dueAssignedServicesCount,
                        averageRating = myAvgRating,
                        reviewsCount = myReviews.size,
                        onOpenEarnings = {
                            pendingProfileSection = "EARNINGS"
                            onOpenProfileTab?.invoke()
                        },
                        onOpenServices = {
                            pendingProfileSection = "SERVICES"
                            onOpenProfileTab?.invoke()
                        },
                        onOpenReviews = {
                            pendingProfileSection = "REVIEWS"
                            onOpenProfileTab?.invoke()
                        },
                        modifier = Modifier.liquidCardEntrance(index = 1)
                    )
                }
            }
        }

        if (presenceMapSnapshot != null) {
            item {
                PresenceMapBannerCard(
                    snapshot = presenceMapSnapshot,
                    onOpenPresenceMap = onOpenPresenceMap,
                    modifier = Modifier.liquidCardEntrance(index = 2)
                )
            }
        }

        if (currentTechnician != null && currentTechnician.isOnline) {
            item {
                val sharingActive = isLiveGpsSharingEnabled && hasLocationPermission && isLocationEnabled
                com.example.ui.components.LiquidGlassCard(
                    shape = RoundedCornerShape(18.dp),
                    tier = com.example.ui.components.GlassTier.CARD,
                    accentTint = if (sharingActive) MaterialTheme.colorScheme.primary else null,
                    elevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidCardEntrance(index = 3)
                        .testTag("tech_live_gps_sharing_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (sharingActive) Icons.Default.GpsFixed else Icons.Default.GpsOff,
                            contentDescription = "وضعیت اشتراک‌گذاری لوکیشن زنده",
                            tint = if (sharingActive) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (sharingActive) {
                                    LiquidGlassStatusPulseDot(
                                        color = MaterialTheme.colorScheme.primary,
                                        isLive = true,
                                        size = 6.dp
                                    )
                                }
                                Text(
                                    text = when {
                                        sharingActive -> "ارسال لوکیشن زنده فعال است"
                                        !hasLocationPermission -> "مجوز مکان برای لوکیشن زنده لازم است"
                                        !isLocationEnabled -> "سرویس مکان (GPS) خاموش است"
                                        else -> "ارسال لوکیشن زنده متوقف است"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }
                            val subText = if (sharingActive && deviceLocation != null) {
                                "آخرین ثبت: ${DeviceLocationTracker.formatFixTimePersian(deviceLocation.timestamp)}"
                            } else {
                                "نمایش موقعیت لحظه‌ای روی نقشه"
                            }
                            Text(
                                text = subText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                        if (!hasLocationPermission) {
                            OutlinedButton(
                                onClick = {
                                    locationPermissionLauncher.launch(DeviceLocationTracker.FOREGROUND_PERMISSIONS)
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("tech_grant_location_permission_button")
                            ) {
                                Text("فعال‌سازی", maxLines = 1)
                            }
                        } else if (!isLocationEnabled) {
                            OutlinedButton(
                                onClick = { DeviceLocationTracker.openLocationSettings(context) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("تنظیمات", maxLines = 1)
                            }
                        } else {
                            Switch(
                                checked = isLiveGpsSharingEnabled,
                                onCheckedChange = onToggleLiveGpsSharing,
                                modifier = Modifier.testTag("tech_live_gps_sharing_switch")
                            )
                        }
                    }
                }
            }
        }

        // System Notification Permission & Test Banner
        if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            item {
                com.example.ui.components.LiquidGlassCard(
                    shape = RoundedCornerShape(18.dp),
                    tier = com.example.ui.components.GlassTier.CARD,
                    accentTint = MaterialTheme.colorScheme.secondary,
                    elevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidCardEntrance(index = 3)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = "دسترسی اعلان",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "اعلان فوری سفارش‌ها",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                            Text(
                                text = "برای دریافت سفارش‌های جدید مجوز اعلان را فعال کنید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("tech_request_notification_permission")
                        ) {
                            Text("فعال‌سازی", maxLines = 1)
                        }
                    }
                }
            }
        }

        when (selectedTab) {
            TechnicianTab.OFFERS -> {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidCardEntrance(index = 0),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "پیشنهادهای کار متناسب با تخصص شما (${PersianDateUtil.formatInt(pendingOffers.size)})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (currentTechnician != null) {
                            val sampleOrder = pendingOffers.firstOrNull()?.let { ordersById[it.orderId] }
                                ?: allRepairOrders.firstOrNull { currentTechnician.matchesCategory(it.serviceCategory) }
                                ?: RepairOrderEntity(
                                    buildingId = currentTechnician.buildingId,
                                    orderCode = "ORD-LIVE",
                                    unitId = "common-area",
                                    unitNumber = 1,
                                    requestedByName = "مدیر ساختمان",
                                    requestedByRole = "MANAGER",
                                    serviceCategory = currentTechnician.specialtiesList().firstOrNull() ?: RepairServiceCategory.GENERAL,
                                    title = "اعزام فوری ${RepairServiceCategory.persianLabel(currentTechnician.specialtiesList().firstOrNull() ?: RepairServiceCategory.GENERAL)}",
                                    description = "نوتیفیکیشن آزمایشی سامانه هوشمند تعمیرکاران",
                                    urgency = RepairUrgency.HIGH
                                )
                            OutlinedButton(
                                onClick = { onSendTestNotification(sampleOrder, currentTechnician) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("tech_send_test_notification_button")
                            ) {
                                Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("اعلان آزمایشی", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                if (currentTechnician == null) {
                    item {
                        EmptyTechnicianStateCard(
                            title = "هنوز پروفایل تعمیرکاری انتخاب نشده است",
                            subtitle = "برای دریافت سفارش‌های تعمیراتی، ابتدا ثبت‌نام کنید.",
                            actionLabel = "ثبت‌نام تعمیرکار",
                            onAction = onOpenRegisterDialog
                        )
                    }
                } else if (!currentTechnician.isOnline) {
                    item {
                        EmptyTechnicianStateCard(
                            title = "شیفت کاری شما در حالت آفلاین است",
                            subtitle = "برای دریافت اعلان‌های اسنپ‌مانند متناسب با حیطه کاری خود، وضعیت را آنلاین کنید.",
                            actionLabel = "آنلاین شدن و دریافت سفارش",
                            onAction = { onToggleOnline(currentTechnician.id, true) }
                        )
                    }
                } else if (pendingOffers.isEmpty()) {
                    item {
                        EmptyTechnicianStateCard(
                            title = "در حال جستجوی سفارش جدید در حیطه ${currentTechnician.specialtiesPersianLabel()}...",
                            subtitle = "به‌محض ثبت یا تأیید سفارش مرتبط در ساختمان، پیشنهاد فوری همراه با نوتیفیکیشن اینجا ظاهر می‌شود.",
                            actionLabel = null,
                            onAction = {}
                        )
                    }
                } else {
                    items(pendingOffers, key = { it.id }) { offer ->
                        TechnicianLiveOfferCard(
                            offer = offer,
                            linkedOrder = ordersById[offer.orderId],
                            formatCurrency = formatCurrency,
                            onAcceptOffer = { eta ->
                                onAcceptOffer(offer, currentTechnician.id, eta)
                            },
                            onDeclineOffer = {
                                onDeclineOffer(offer.id, currentTechnician.id)
                            }
                        )
                    }
                }

                if (allNotifications.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "تاریخچه اعلان‌های اخیر (${PersianDateUtil.formatInt(allNotifications.size)})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    items(allNotifications.take(10), key = { "hist-${it.id}" }) { itemOffer ->
                        TechnicianOfferHistoryRow(offer = itemOffer)
                    }
                }
            }

            TechnicianTab.ACTIVE_JOBS -> {
                val unreadJobsCount = activeOrders.count { governance.unreadCountForOrder(it.id) > 0 }
                val awaitingJobsCount = activeOrders.count { governance.isOrderAwaitingReply(it.id) }
                val inProgressJobsCount = activeOrders.count {
                    it.status !in setOf(RepairOrderStatus.COMPLETED, RepairOrderStatus.PAID, RepairOrderStatus.CANCELLED)
                }
                val doneJobsCount = activeOrders.count {
                    it.status in setOf(RepairOrderStatus.COMPLETED, RepairOrderStatus.PAID)
                }
                val filteredJobs = when (activeJobFilter) {
                    "IN_PROGRESS" -> activeOrders.filter {
                        it.status !in setOf(RepairOrderStatus.COMPLETED, RepairOrderStatus.PAID, RepairOrderStatus.CANCELLED)
                    }
                    "UNREAD" -> activeOrders.filter { governance.unreadCountForOrder(it.id) > 0 }
                    "AWAITING" -> activeOrders.filter { governance.isOrderAwaitingReply(it.id) }
                    "DONE" -> activeOrders.filter {
                        it.status in setOf(RepairOrderStatus.COMPLETED, RepairOrderStatus.PAID)
                    }
                    else -> activeOrders
                }

                if (resolvedBuildingLat != null && resolvedBuildingLng != null) {
                    item {
                        BuildingNavigationGuidanceCard(
                            buildingName = resolvedBuildingName,
                            buildingLat = resolvedBuildingLat,
                            buildingLng = resolvedBuildingLng,
                            deviceLocation = deviceLocation,
                            onOpenNavigationChooser = { showNavigationChooser = true }
                        )
                    }
                }
                item {
                    Text(
                        text = "کارهای فعال و پذیرفته‌شده من (${PersianDateUtil.formatInt(activeOrders.size)})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.liquidCardEntrance(index = 0)
                    )
                }
                if (activeOrders.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "ALL" to "همه (${PersianDateUtil.formatInt(activeOrders.size)})",
                                "IN_PROGRESS" to "در حال اجرا (${PersianDateUtil.formatInt(inProgressJobsCount)})",
                                "UNREAD" to "پیام جدید (${PersianDateUtil.formatInt(unreadJobsCount)})",
                                "AWAITING" to "در انتظار پاسخ (${PersianDateUtil.formatInt(awaitingJobsCount)})",
                                "DONE" to "تکمیل‌شده (${PersianDateUtil.formatInt(doneJobsCount)})"
                            ).forEach { (key, label) ->
                                LiquidGlassFilterChip(
                                    selected = activeJobFilter == key,
                                    onClick = { activeJobFilter = key },
                                    modifier = Modifier.testTag("tech_jobs_filter_$key")
                                ) {
                                    Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                }
                            }
                        }
                    }
                }
                if (activeOrders.isEmpty()) {
                    item {
                        EmptyTechnicianStateCard(
                            title = "هنوز سفارشی توسط شما پذیرفته نشده است",
                            subtitle = "از بخش «پیشنهادها»، سفارش متناسب با تخصص خود را بپذیرید تا در این فهرست قرار گیرد.",
                            actionLabel = null,
                            onAction = {}
                        )
                    }
                } else if (filteredJobs.isEmpty()) {
                    item {
                        EmptyTechnicianStateCard(
                            title = "سفارشی در این فیلتر یافت نشد",
                            subtitle = "برای مشاهده همه کارهای پذیرفته‌شده، فیلتر را روی «همه» بگذارید.",
                            actionLabel = "نمایش همه کارها",
                            onAction = { activeJobFilter = "ALL" }
                        )
                    }
                } else {
                    items(filteredJobs, key = { it.id }) { order ->
                        TechnicianActiveJobCard(
                            order = order,
                            formatCurrency = formatCurrency,
                            onStartWork = { onStartOrderWork(order) },
                            onOpenCompleteInvoice = { completingOrder = order },
                            onNavigateToBuilding = if (hasBuildingCoords) {
                                { showNavigationChooser = true }
                            } else null,
                            jobPhotoSet = jobPhotos[order.id],
                            onSaveJobPhoto = if (onSaveJobPhoto != null) {
                                { isBefore, uri -> onSaveJobPhoto(order.id, isBefore, uri) }
                            } else null,
                            onAddWarrantyClick = if (onAddWarrantyForOrderClick != null) {
                                { onAddWarrantyForOrderClick(order) }
                            } else null
                        )
                    }
                }
            }

            TechnicianTab.PROMOTIONS -> {
                item {
                    val myOffers = remember(serviceOffers, currentTechnician) {
                        if (currentTechnician == null) emptyList()
                        else serviceOffers.filter { it.technicianId == currentTechnician.id }
                    }
                    if (currentTechnician == null) {
                        EmptyTechnicianStateCard(
                            title = "ابتدا پروفایل تعمیرکار خود را ثبت کنید",
                            subtitle = "برای انتشار آگهی‌های تخفیف‌دار در تابلو اعلانات ساختمان، ثبت‌نام سرویس‌کار لازم است.",
                            actionLabel = "ثبت‌نام سرویس‌کار",
                            onAction = onOpenRegisterDialog
                        )
                    } else {
                        ServiceOffersBulletinBoard(
                            offers = myOffers,
                            formatCurrency = formatCurrency,
                            isTechnicianEditor = true,
                            isManagerModerator = false,
                            canBookOffers = false,
                            onCreateOfferClick = onCreateOfferClick,
                            onEditOfferClick = onEditOfferClick,
                            onToggleActiveClick = onToggleOfferActiveClick,
                            onDeleteOfferClick = onDeleteOfferClick
                        )
                    }
                }
            }

            TechnicianTab.PROFILE -> {
                if (currentTechnician != null) {
                    item {
                        com.example.ui.components.LiquidGlassCard(
                            shape = RoundedCornerShape(22.dp),
                            tier = com.example.ui.components.GlassTier.CARD,
                            elevation = 5.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidCardEntrance(index = 0)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val completedJobs = remember(allRepairOrders, currentTechnician) {
                                    allRepairOrders.filter {
                                        matchesTechnicianOrder(currentTechnician, it) &&
                                            it.status in setOf(RepairOrderStatus.COMPLETED, RepairOrderStatus.PAID)
                                    }
                                }
                                val totalEarnings = remember(completedJobs) {
                                    completedJobs.sumOf { if (it.finalCost > 0L) it.finalCost else it.estimatedCost }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "مشخصات و عملکرد کاری",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (currentTechnician.isVerified) {
                                        Icon(
                                            imageVector = Icons.Default.Verified,
                                            contentDescription = "تأیید صلاحیت‌شده",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().testTag("tech_profile_stats_row"),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .glassInnerWell(
                                                shape = RoundedCornerShape(14.dp),
                                                accentTint = MaterialTheme.colorScheme.primary
                                            )
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                "کارهای تکمیل‌شده",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                            )
                                            LiquidGlassAnimatedText(
                                                text = "${PersianDateUtil.formatInt(completedJobs.size)} مورد",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1,
                                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .glassInnerWell(
                                                shape = RoundedCornerShape(14.dp),
                                                accentTint = com.example.ui.theme.StatusSuccess
                                            )
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                "مجموع درآمد",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                            )
                                            LiquidGlassAnimatedText(
                                                text = formatCurrency(totalEarnings),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = com.example.ui.theme.StatusSuccess,
                                                maxLines = 1,
                                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                Text(
                                    "نام: ${currentTechnician.fullName}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                                Text(
                                    "تلفن تماس: ${PersianDateUtil.toPersianDigits(currentTechnician.phoneNumber)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                                if (currentTechnician.companyName.isNotBlank()) {
                                    Text(
                                        "شرکت / کارگاه: ${currentTechnician.companyName}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "حیطه‌های فعال: ${currentTechnician.specialtiesPersianLabel()}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                                TechnicianReviewsSummaryCard(
                                    reviews = myReviews,
                                    fallbackAverage = currentTechnician.ratingAverage,
                                    completedJobsCount = completedJobs.size
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onOpenEditProfileDialog(currentTechnician) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("tech_profile_edit_button")
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("ویرایش تخصص‌ها", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                    }
                                    if (allowUserSwitching) {
                                        OutlinedButton(
                                            onClick = onOpenRegisterDialog,
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Text("تعمیرکار جدید", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (onOpenEditResumeDialog != null) {
                        item {
                            TechnicianSelfResumeCard(
                                technician = currentTechnician,
                                resume = technicianResumes[currentTechnician.id],
                                onEditResumeClick = { onOpenEditResumeDialog(currentTechnician) }
                            )
                        }
                    }

                    item {
                        TechnicianEarningsStatementCard(
                            technician = currentTechnician,
                            allOrders = allRepairOrders,
                            buildingName = resolvedBuildingName,
                            formatCurrency = formatCurrency,
                            onExportMessage = onFeedbackMessage
                        )
                    }

                    item {
                        TechnicianAssignedServicesCard(
                            technician = currentTechnician,
                            services = scheduledServices,
                            dueSoonDays = serviceReminderDaysBefore
                        )
                    }

                    if (offlineQueueCount > 0 || !activeSyncError.isNullOrBlank()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (!activeSyncError.isNullOrBlank()) {
                                    com.example.ui.theme.StatusErrorContainer.copy(alpha = 0.6f)
                                } else {
                                    com.example.ui.theme.StatusWarningContainer.copy(alpha = 0.65f)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tech_offline_sync_queue_card")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = if (offlineQueueCount > 0) {
                                                "${PersianDateUtil.formatInt(offlineQueueCount)} تغییر ابری در صف آفلاین منتظر ارسال است"
                                            } else {
                                                "هشدار همگام‌سازی ابری"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (!activeSyncError.isNullOrBlank()) {
                                            Text(
                                                text = activeSyncError,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                    if (onRetryOfflineQueue != null) {
                                        OutlinedButton(
                                            onClick = onRetryOfflineQueue,
                                            enabled = !isRetryingQueue,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("tech_btn_retry_offline_queue")
                                        ) {
                                            Text(if (isRetryingQueue) "در حال ارسال..." else "تلاش مجدد", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }

    completingOrder?.let { target ->
        if (currentTechnician != null) {
            TechnicianCompleteInvoiceDialog(
                order = target,
                onDismiss = { completingOrder = null },
                onConfirmComplete = { cost, parts, note ->
                    onCompleteOrder(target.id, currentTechnician.id, cost, parts, note)
                    completingOrder = null
                }
            )
        }
    }

    if (showNavigationChooser && resolvedBuildingLat != null && resolvedBuildingLng != null) {
        NavigationAppsChooserDialog(
            destinationTitle = resolvedBuildingName,
            destinationAddress = resolvedBuildingAddress,
            destinationLat = resolvedBuildingLat,
            destinationLng = resolvedBuildingLng,
            deviceLocation = deviceLocation,
            onDismiss = { showNavigationChooser = false }
        )
    }
}
