package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.ServiceOfferEntity
import com.example.data.model.TechnicianEntity
import com.example.data.repository.UnitDebtSplit
import com.example.ui.components.FloatingMapFilterStrip
import com.example.ui.components.FloatingMapSideControls
import com.example.ui.components.FloatingMapTopBar
import com.example.ui.components.FloatingMapZoomControls
import com.example.ui.components.FloatingPickerConfirmBar
import com.example.ui.components.FloatingSelectedPinCard
import com.example.ui.components.GpsNeighborhoodMapCanvas
import com.example.ui.components.MapClusterPickerPopupDialog
import com.example.ui.components.MapDirectoryPopupDialog
import com.example.ui.components.MapFloorPlanPopupDialog
import com.example.ui.components.MapFollowMode
import com.example.ui.components.MapGpsPrivacyPopupDialog
import com.example.ui.components.MapLayersPopupDialog
import com.example.ui.components.MapLegendPopupDialog
import com.example.ui.components.MapOffersPopupDialog
import com.example.ui.components.MapPinDetailsPopupDialog
import com.example.ui.components.MapSearchPopupDialog
import com.example.ui.components.NavigationAppsChooserDialog
import com.example.ui.components.isDefaultFallbackLocation
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import com.example.ui.viewmodel.PresenceFilter
import com.example.ui.viewmodel.PresenceMapSnapshot
import com.example.ui.viewmodel.PresencePin
import com.example.ui.viewmodel.PresencePinCategory
import com.example.ui.viewmodel.UserRole
import com.example.util.DeviceGeoPoint
import com.example.util.DeviceLocationTracker
import com.example.util.MapNavigationHelper
import com.example.util.MapRouteResult
import com.example.util.MapTileLayer

private enum class ActiveMapPopup {
    NONE,
    SEARCH,
    LAYERS,
    LEGEND,
    GPS_PRIVACY,
    DIRECTORY,
    PIN_DETAILS,
    OFFERS,
    FLOOR_PLAN,
    NAVIGATION
}

@Composable
fun PresenceMapScreen(
    snapshot: PresenceMapSnapshot,
    currentRole: UserRole,
    currentTechnician: TechnicianEntity?,
    deviceLocation: DeviceGeoPoint?,
    onBack: () -> Unit,
    onRefreshGpsLocation: (pinCurrentTechnician: Boolean) -> Unit,
    onLiveDeviceLocation: (DeviceGeoPoint) -> Unit = {},
    onUpdateTechnicianZone: (techId: String, zoneLabel: String) -> Unit,
    onRecordVisitorExit: (visitorLogId: String) -> Unit,
    onOpenOrderById: ((String) -> Unit)? = null,
    serviceOffers: List<ServiceOfferEntity> = emptyList(),
    isLiveGpsSharingEnabled: Boolean = true,
    onToggleLiveGpsSharing: (Boolean) -> Unit = {},
    isMissionOnlyGpsEnabled: Boolean = true,
    onToggleMissionOnlyGps: (Boolean) -> Unit = {},
    initialTileLayerName: String = "STANDARD",
    onTileLayerChanged: (String) -> Unit = {},
    onBookOfferClick: ((ServiceOfferEntity) -> Unit)? = null,
    onSaveBuildingLocation: ((Double, Double) -> Unit)? = null,
    formatCurrency: (Long) -> String = { "%,d تومان".format(it) },
    debtSplits: Map<String, UnitDebtSplit> = emptyMap(),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val initialLayer = remember(initialTileLayerName) {
        MapTileLayer.entries.firstOrNull { it.name.equals(initialTileLayerName, ignoreCase = true) }
            ?: MapTileLayer.STANDARD
    }
    var tileLayer by remember(initialLayer) { mutableStateOf(initialLayer) }
    var activeFilter by remember { mutableStateOf(PresenceFilter.ALL) }
    var selectedPin by remember { mutableStateOf<PresencePin?>(null) }
    var focusPinTarget by remember { mutableStateOf<PresencePin?>(null) }
    var focusLatLngTarget by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var focusTargetZoom by remember { mutableStateOf<Float?>(null) }
    var focusRequestNonce by remember { mutableIntStateOf(0) }
    var zoomCommandNonce by remember { mutableIntStateOf(0) }
    var zoomCommandDelta by remember { mutableFloatStateOf(0f) }
    var followMode by remember { mutableStateOf(MapFollowMode.NONE) }
    var activePopup by remember { mutableStateOf(ActiveMapPopup.NONE) }
    var clusterPopupPins by remember { mutableStateOf<List<PresencePin>?>(null) }
    var activeRoute by remember { mutableStateOf<MapRouteResult?>(null) }

    // On-map crosshair building location picker mode
    var isPickerMode by remember { mutableStateOf(false) }
    var pickerLat by remember(snapshot.buildingLat) { mutableDoubleStateOf(snapshot.buildingLat) }
    var pickerLng by remember(snapshot.buildingLng) { mutableDoubleStateOf(snapshot.buildingLng) }

    BackHandler(enabled = isPickerMode || activePopup != ActiveMapPopup.NONE || clusterPopupPins != null) {
        when {
            clusterPopupPins != null -> clusterPopupPins = null
            activePopup != ActiveMapPopup.NONE -> activePopup = ActiveMapPopup.NONE
            isPickerMode -> isPickerMode = false
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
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
            onRefreshGpsLocation(currentRole == UserRole.TECHNICIAN)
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

    DisposableEffect(hasLocationPermission, isLocationEnabled) {
        if (hasLocationPermission && isLocationEnabled) {
            val stopUpdates = DeviceLocationTracker.startLocationUpdates(context) { point ->
                onLiveDeviceLocation(point)
            }
            onDispose { stopUpdates() }
        } else {
            onDispose { }
        }
    }

    LaunchedEffect(hasLocationPermission, isLocationEnabled) {
        if (hasLocationPermission && isLocationEnabled) {
            onRefreshGpsLocation(false)
        }
    }

    val visiblePins = remember(snapshot.pins, activeFilter) {
        snapshot.pins.filter { pin ->
            when (activeFilter) {
                PresenceFilter.ALL -> true
                PresenceFilter.PEOPLE_INSIDE -> pin.category in setOf(
                    PresencePinCategory.BUILDING_ANCHOR,
                    PresencePinCategory.MY_GPS,
                    PresencePinCategory.VISITOR_INSIDE
                )
                PresenceFilter.TECHNICIANS -> pin.category in setOf(
                    PresencePinCategory.BUILDING_ANCHOR,
                    PresencePinCategory.MY_GPS,
                    PresencePinCategory.TECH_ONLINE,
                    PresencePinCategory.TECH_DISPATCHED,
                    PresencePinCategory.TECH_OFFLINE
                )
                PresenceFilter.ACTIVE_DISPATCH -> pin.category in setOf(
                    PresencePinCategory.BUILDING_ANCHOR,
                    PresencePinCategory.TECH_DISPATCHED,
                    PresencePinCategory.VISITOR_INSIDE
                )
                PresenceFilter.ACTIVE_HOMES -> pin.category in setOf(
                    PresencePinCategory.BUILDING_ANCHOR,
                    PresencePinCategory.MY_GPS,
                    PresencePinCategory.ACTIVE_SERVICE_HOME
                )
                PresenceFilter.DISCOUNT_OFFERS -> pin.category == PresencePinCategory.BUILDING_ANCHOR ||
                    pin.category == PresencePinCategory.MY_GPS ||
                    pin.bestDiscountPercent > 0
            }
        }
    }

    val currentSelectedPin = remember(visiblePins, selectedPin) {
        val currentId = selectedPin?.id
        visiblePins.find { it.id == currentId } ?: visiblePins.firstOrNull {
            it.category != PresencePinCategory.BUILDING_ANCHOR
        } ?: visiblePins.firstOrNull()
    }

    val compassBearingDeg = remember(deviceLocation, snapshot.buildingLat, snapshot.buildingLng) {
        if (deviceLocation != null) {
            MapNavigationHelper.computeBearingDegrees(
                deviceLocation.latitude,
                deviceLocation.longitude,
                snapshot.buildingLat,
                snapshot.buildingLng
            ).toFloat()
        } else 0f
    }

    val isDarkMap = tileLayer.isDark
    val canPickBuilding = currentRole == UserRole.MANAGER && onSaveBuildingLocation != null
    val isDefaultCoords = isDefaultFallbackLocation(snapshot.buildingLat, snapshot.buildingLng)

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("presence_map_screen")
    ) {
        // 100% Edge-to-Edge Full-Screen Interactive Map Canvas
        GpsNeighborhoodMapCanvas(
            snapshot = snapshot,
            visiblePins = visiblePins,
            selectedPinId = currentSelectedPin?.id,
            tileLayer = tileLayer,
            onSelectPin = { pin ->
                selectedPin = pin
                focusLatLngTarget = null
                focusPinTarget = pin
                focusTargetZoom = null
                focusRequestNonce++
            },
            focusPinTarget = focusPinTarget,
            focusLatLngTarget = focusLatLngTarget,
            focusTargetZoom = focusTargetZoom,
            focusRequestNonce = focusRequestNonce,
            followMode = followMode,
            onManualPanBreakFollow = {
                if (followMode != MapFollowMode.NONE) followMode = MapFollowMode.NONE
            },
            onClusterClick = { pins -> clusterPopupPins = pins },
            onRouteUpdated = { activeRoute = it },
            isPickerMode = isPickerMode,
            onCenterCoordsChanged = { lat, lng ->
                pickerLat = lat
                pickerLng = lng
            },
            zoomCommandNonce = zoomCommandNonce,
            zoomCommandDelta = zoomCommandDelta,
            topBadgePadding = 128.dp,
            bottomAttributionPadding = 16.dp,
            modifier = Modifier.fillMaxSize()
        )

        // Floating Building Location Picker Crosshair (tip anchored at exact map center)
        if (isPickerMode) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(56.dp)
                    .testTag("map_picker_crosshair")
            ) {
                // Exact center target dot
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                )
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = "نشانگر انتخاب موقعیت ساختمان",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(48.dp)
                        .offset(y = (-24).dp)
                )
            }
        }

        // Floating Top Bar + Filter Strip (safe area aware)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FloatingMapTopBar(
                buildingName = snapshot.buildingName,
                isDarkMap = isDarkMap,
                onBack = {
                    if (isPickerMode) isPickerMode = false else onBack()
                },
                onOpenSearch = { activePopup = ActiveMapPopup.SEARCH },
                onOpenFloorPlan = { activePopup = ActiveMapPopup.FLOOR_PLAN }
            )

            AnimatedVisibility(visible = !isPickerMode, enter = fadeIn(), exit = fadeOut()) {
                FloatingMapFilterStrip(
                    snapshot = snapshot,
                    activeFilter = activeFilter,
                    isDarkMap = isDarkMap,
                    onSelectFilter = { activeFilter = it }
                )
            }

            if (!isPickerMode && isDefaultCoords && canPickBuilding) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = StatusWarningContainer.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.45f)),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .clickable {
                            pickerLat = snapshot.buildingLat
                            pickerLng = snapshot.buildingLng
                            isPickerMode = true
                        }
                        .testTag("presence_fallback_location_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.EditLocationAlt,
                            contentDescription = null,
                            tint = OnStatusWarningContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "موقعیت ساختمان پیش‌فرض است • برای ثبت دقیق لمس کنید",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnStatusWarningContainer
                        )
                    }
                }
            }
        }

        // Floating Side Tool Stack (TopEnd below top bar & filter strip; never overlaps zoom controls)
        AnimatedVisibility(
            visible = !isPickerMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(end = 12.dp, top = if (isDefaultCoords && canPickBuilding) 162.dp else 124.dp)
        ) {
            FloatingMapSideControls(
                isDarkMap = isDarkMap,
                compassBearingDeg = compassBearingDeg,
                canPickBuildingLocation = canPickBuilding,
                hasOffers = serviceOffers.isNotEmpty(),
                isGpsReady = hasLocationPermission && isLocationEnabled && deviceLocation != null,
                onOpenLayers = { activePopup = ActiveMapPopup.LAYERS },
                onOpenLegend = { activePopup = ActiveMapPopup.LEGEND },
                onCompassClick = {
                    focusLatLngTarget = snapshot.buildingLat to snapshot.buildingLng
                    focusPinTarget = null
                    focusTargetZoom = 16.0f
                    focusRequestNonce++
                    followMode = MapFollowMode.BUILDING
                },
                onOpenGpsSheet = { activePopup = ActiveMapPopup.GPS_PRIVACY },
                onOpenDirectory = { activePopup = ActiveMapPopup.DIRECTORY },
                onOpenOffers = { activePopup = ActiveMapPopup.OFFERS },
                onStartBuildingPicker = {
                    pickerLat = snapshot.buildingLat
                    pickerLng = snapshot.buildingLng
                    followMode = MapFollowMode.NONE
                    isPickerMode = true
                }
            )
        }

        // Floating Bottom Zoom + Follow Lock Cluster (opposite edge from side tools)
        FloatingMapZoomControls(
            followMode = followMode,
            isDarkMap = isDarkMap,
            onZoomIn = {
                zoomCommandDelta = 0.8f
                zoomCommandNonce++
            },
            onZoomOut = {
                zoomCommandDelta = -0.8f
                zoomCommandNonce++
            },
            onCycleFollowMode = {
                followMode = when (followMode) {
                    MapFollowMode.NONE -> if (deviceLocation != null) MapFollowMode.MY_GPS else MapFollowMode.BUILDING
                    MapFollowMode.MY_GPS -> MapFollowMode.BUILDING
                    MapFollowMode.BUILDING -> MapFollowMode.NONE
                }
                if (followMode == MapFollowMode.BUILDING) {
                    focusLatLngTarget = snapshot.buildingLat to snapshot.buildingLng
                    focusPinTarget = null
                    focusTargetZoom = 16.0f
                    focusRequestNonce++
                } else if (followMode == MapFollowMode.MY_GPS && deviceLocation != null) {
                    focusLatLngTarget = deviceLocation.latitude to deviceLocation.longitude
                    focusPinTarget = null
                    focusTargetZoom = 16.5f
                    focusRequestNonce++
                }
            },
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = 12.dp, bottom = if (isPickerMode || currentSelectedPin != null) 168.dp else 20.dp)
        )

        // Floating Bottom Card (Selected Pin Summary OR Crosshair Picker Confirmation)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            AnimatedVisibility(
                visible = isPickerMode,
                enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut()
            ) {
                FloatingPickerConfirmBar(
                    lat = pickerLat,
                    lng = pickerLng,
                    isDarkMap = isDarkMap,
                    onConfirm = {
                        onSaveBuildingLocation?.invoke(pickerLat, pickerLng)
                        isPickerMode = false
                    },
                    onCancel = { isPickerMode = false },
                    modifier = Modifier.widthIn(max = 560.dp)
                )
            }

            AnimatedVisibility(
                visible = !isPickerMode && currentSelectedPin != null,
                enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut()
            ) {
                currentSelectedPin?.let { pin ->
                    FloatingSelectedPinCard(
                        pin = pin,
                        activeRoute = activeRoute,
                        isDarkMap = isDarkMap,
                        onOpenDetails = { activePopup = ActiveMapPopup.PIN_DETAILS },
                        onOpenNavigation = { activePopup = ActiveMapPopup.NAVIGATION },
                        modifier = Modifier.widthIn(max = 560.dp)
                    )
                }
            }
        }
    }

    // All secondary pages, forms, lists, and inspectors open strictly as popups!
    when (activePopup) {
        ActiveMapPopup.NONE -> Unit
        ActiveMapPopup.LAYERS -> MapLayersPopupDialog(
            selectedLayer = tileLayer,
            onSelectLayer = { layer ->
                tileLayer = layer
                onTileLayerChanged(layer.name)
            },
            onDismiss = { activePopup = ActiveMapPopup.NONE }
        )
        ActiveMapPopup.LEGEND -> MapLegendPopupDialog(
            onDismiss = { activePopup = ActiveMapPopup.NONE }
        )
        ActiveMapPopup.SEARCH -> MapSearchPopupDialog(
            pins = snapshot.pins,
            canSetBuildingLocation = canPickBuilding,
            onSelectPin = { pin ->
                selectedPin = pin
                focusLatLngTarget = null
                focusPinTarget = pin
                focusTargetZoom = 16.8f
                focusRequestNonce++
            },
            onSelectPlace = { place ->
                followMode = MapFollowMode.NONE
                focusPinTarget = null
                focusLatLngTarget = place.latitude to place.longitude
                focusTargetZoom = 15.8f
                focusRequestNonce++
            },
            onSetBuildingLocationFromPlace = { place ->
                onSaveBuildingLocation?.invoke(place.latitude, place.longitude)
                focusPinTarget = null
                focusLatLngTarget = place.latitude to place.longitude
                focusTargetZoom = 16.2f
                focusRequestNonce++
            },
            onDismiss = { activePopup = ActiveMapPopup.NONE }
        )
        ActiveMapPopup.GPS_PRIVACY -> MapGpsPrivacyPopupDialog(
            hasLocationPermission = hasLocationPermission,
            isLocationEnabled = isLocationEnabled,
            deviceLocation = deviceLocation,
            currentRole = currentRole,
            currentTechnician = currentTechnician,
            snapshot = snapshot,
            isLiveGpsSharingEnabled = isLiveGpsSharingEnabled,
            isMissionOnlyGpsEnabled = isMissionOnlyGpsEnabled,
            onRequestPermission = {
                locationPermissionLauncher.launch(DeviceLocationTracker.FOREGROUND_PERMISSIONS)
            },
            onOpenLocationSettings = { DeviceLocationTracker.openLocationSettings(context) },
            onRefreshGpsLocation = onRefreshGpsLocation,
            onUpdateTechnicianZone = onUpdateTechnicianZone,
            onToggleLiveGpsSharing = onToggleLiveGpsSharing,
            onToggleMissionOnlyGps = onToggleMissionOnlyGps,
            onOpenNavigationChooser = { activePopup = ActiveMapPopup.NAVIGATION },
            onDismiss = { activePopup = ActiveMapPopup.NONE }
        )
        ActiveMapPopup.DIRECTORY -> MapDirectoryPopupDialog(
            snapshot = snapshot,
            visiblePins = visiblePins,
            currentSelectedPinId = currentSelectedPin?.id,
            onSelectPin = { pin ->
                selectedPin = pin
                focusLatLngTarget = null
                focusPinTarget = pin
                focusTargetZoom = 16.8f
                focusRequestNonce++
            },
            onDismiss = { activePopup = ActiveMapPopup.NONE }
        )
        ActiveMapPopup.PIN_DETAILS -> currentSelectedPin?.let { pin ->
            MapPinDetailsPopupDialog(
                pin = pin,
                deviceLocation = deviceLocation,
                serviceOffers = serviceOffers,
                canBookOffers = currentRole != UserRole.TECHNICIAN,
                formatCurrency = formatCurrency,
                onRecordVisitorExit = onRecordVisitorExit,
                onOpenOrderById = onOpenOrderById,
                onBookOfferClick = onBookOfferClick,
                onDismiss = { activePopup = ActiveMapPopup.NONE }
            )
        }
        ActiveMapPopup.OFFERS -> MapOffersPopupDialog(
            offers = serviceOffers,
            formatCurrency = formatCurrency,
            canBookOffers = currentRole != UserRole.TECHNICIAN && onBookOfferClick != null,
            onBookOfferClick = { onBookOfferClick?.invoke(it) },
            onDismiss = { activePopup = ActiveMapPopup.NONE }
        )
        ActiveMapPopup.FLOOR_PLAN -> MapFloorPlanPopupDialog(
            snapshot = snapshot,
            selectedPinId = currentSelectedPin?.id,
            debtSplits = debtSplits,
            onSelectPin = { pin ->
                selectedPin = pin
                activePopup = ActiveMapPopup.PIN_DETAILS
            },
            onDismiss = { activePopup = ActiveMapPopup.NONE }
        )
        ActiveMapPopup.NAVIGATION -> NavigationAppsChooserDialog(
            destinationTitle = snapshot.buildingName,
            destinationAddress = snapshot.buildingAddress,
            destinationLat = snapshot.buildingLat,
            destinationLng = snapshot.buildingLng,
            deviceLocation = deviceLocation,
            onDismiss = { activePopup = ActiveMapPopup.NONE }
        )
    }

    clusterPopupPins?.let { pins ->
        MapClusterPickerPopupDialog(
            pins = pins,
            onSelectPin = { pin ->
                selectedPin = pin
                focusPinTarget = pin
                focusLatLngTarget = null
                focusTargetZoom = 17.8f
                focusRequestNonce++
                clusterPopupPins = null
            },
            onDismiss = { clusterPopupPins = null }
        )
    }
}
