package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.viewmodel.PresenceMapSnapshot
import com.example.ui.viewmodel.PresencePin
import com.example.ui.viewmodel.PresencePinCategory
import com.example.util.DeviceLocationTracker
import com.example.util.MapClusterRenderItem
import com.example.util.MapRouteResult
import com.example.util.MapTileCoord
import com.example.util.MapTileLayer
import com.example.util.MapTileLoadOutcome
import com.example.util.OnlineMapIntelligence
import com.example.util.OsmMapTileCache
import com.example.util.PersianDateUtil
import com.example.util.WebMercatorProjection
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

enum class MapFollowMode(val persianLabel: String) {
    NONE("آزاد"),
    BUILDING("قفل روی ساختمان"),
    MY_GPS("قفل روی من")
}

@Composable
fun GpsNeighborhoodMapCanvas(
    snapshot: PresenceMapSnapshot,
    visiblePins: List<PresencePin>,
    selectedPinId: String?,
    onSelectPin: (PresencePin) -> Unit,
    tileLayer: MapTileLayer = MapTileLayer.STANDARD,
    focusPinTarget: PresencePin? = null,
    focusLatLngTarget: Pair<Double, Double>? = null,
    focusTargetZoom: Float? = null,
    focusRequestNonce: Int = 0,
    followMode: MapFollowMode = MapFollowMode.NONE,
    onManualPanBreakFollow: () -> Unit = {},
    onClusterClick: (List<PresencePin>) -> Unit = {},
    onRouteUpdated: (MapRouteResult?) -> Unit = {},
    isPickerMode: Boolean = false,
    onCenterCoordsChanged: (Double, Double) -> Unit = { _, _ -> },
    zoomCommandNonce: Int = 0,
    zoomCommandDelta: Float = 0f,
    topBadgePadding: Dp = 12.dp,
    bottomAttributionPadding: Dp = 12.dp,
    onMapTouchActive: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tileCache = remember(context) { OsmMapTileCache(context) }

    var zoomLevel by remember { mutableFloatStateOf(16.0f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var tileRevision by remember { mutableIntStateOf(0) }
    var retryNonce by remember { mutableIntStateOf(0) }
    var isLoadingTiles by remember { mutableStateOf(false) }
    var isOfflineTileState by remember { mutableStateOf(false) }
    var activeRoute by remember { mutableStateOf<MapRouteResult?>(null) }

    val primaryColor = MaterialTheme.colorScheme.primary
    val isDarkMap = tileLayer.isDark
    val bgColor = if (isDarkMap) Color(0xFF0E1319) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val roadColor = if (isDarkMap) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.30f)
    val blockColor = if (isDarkMap) Color(0xFF17202A) else MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
    val radarColor = if (isDarkMap) Color(0xFF7CB4FF).copy(alpha = 0.28f) else primaryColor.copy(alpha = 0.30f)

    // Determine route origin pin: selected tech/my-gps -> dispatched tech -> my-gps
    val routeOriginPin = remember(visiblePins, selectedPinId) {
        visiblePins.find {
            it.id == selectedPinId &&
                it.category in setOf(
                    PresencePinCategory.TECH_DISPATCHED,
                    PresencePinCategory.TECH_ONLINE,
                    PresencePinCategory.TECH_OFFLINE,
                    PresencePinCategory.MY_GPS
                ) &&
                it.latitude != null && it.longitude != null
        } ?: visiblePins.find {
            it.category == PresencePinCategory.TECH_DISPATCHED && it.latitude != null && it.longitude != null
        } ?: visiblePins.find {
            it.category == PresencePinCategory.MY_GPS && it.latitude != null && it.longitude != null
        }
    }

    // Fetch live road route polyline (with graceful fallback curve)
    LaunchedEffect(
        routeOriginPin?.id,
        routeOriginPin?.latitude,
        routeOriginPin?.longitude,
        snapshot.buildingLat,
        snapshot.buildingLng,
        isPickerMode
    ) {
        if (isPickerMode || routeOriginPin?.latitude == null || routeOriginPin.longitude == null) {
            activeRoute = null
            onRouteUpdated(null)
            return@LaunchedEffect
        }
        val fromLat = routeOriginPin.latitude
        val fromLng = routeOriginPin.longitude
        val dist = DeviceLocationTracker.haversineDistanceMeters(
            fromLat, fromLng, snapshot.buildingLat, snapshot.buildingLng
        )
        if (dist <= 35.0) {
            activeRoute = null
            onRouteUpdated(null)
            return@LaunchedEffect
        }
        // Immediately show curved fallback while road geometry loads
        val initialFallback = OnlineMapIntelligence.buildFallbackCurveRoute(
            fromLat, fromLng, snapshot.buildingLat, snapshot.buildingLng
        )
        activeRoute = initialFallback
        onRouteUpdated(initialFallback)

        val roadResult = OnlineMapIntelligence.fetchRoadRoute(
            fromLat, fromLng, snapshot.buildingLat, snapshot.buildingLng
        )
        activeRoute = roadResult
        onRouteUpdated(roadResult)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .clipToBounds()
            .testTag("gps_radar_map_canvas")
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    onMapTouchActive(true)
                    try {
                        do {
                            val event = awaitPointerEvent()
                        } while (event.changes.any { it.pressed })
                    } finally {
                        onMapTouchActive(false)
                    }
                }
            }
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    if (pan.x != 0f || pan.y != 0f) {
                        onManualPanBreakFollow()
                    }
                    if (zoom != 1f) {
                        val oldZoom = zoomLevel
                        val deltaZoom = ln(zoom.toDouble()).toFloat() / ln(2.0).toFloat()
                        val newZoom = (oldZoom + deltaZoom).coerceIn(11.5f, 18.8f)
                        val scaleFactor = 2f.pow(newZoom - oldZoom)
                        zoomLevel = newZoom
                        panX = (panX * scaleFactor).coerceIn(-160000f, 160000f)
                        panY = (panY * scaleFactor).coerceIn(-160000f, 160000f)
                    }
                    panX = (panX + pan.x).coerceIn(-160000f, 160000f)
                    panY = (panY + pan.y).coerceIn(-160000f, 160000f)
                }
            }
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val heightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        val tileZ = zoomLevel.roundToInt().coerceIn(11, 18)
        val baseTilePx = with(density) { 256.dp.toPx() }
        val tileDisplayPx = (baseTilePx * 2f.pow(zoomLevel - tileZ)).coerceAtLeast(96f)

        fun centerOnCoords(lat: Double, lng: Double, newZoom: Float? = null) {
            val resolvedZ = (newZoom ?: zoomLevel).coerceIn(11.5f, 18.8f)
            zoomLevel = resolvedZ
            val targetTileZ = resolvedZ.roundToInt().coerceIn(11, 18)
            val targetTilePx = baseTilePx * 2f.pow(resolvedZ - targetTileZ)
            val bTileX = WebMercatorProjection.lngToTileX(snapshot.buildingLng, targetTileZ)
            val bTileY = WebMercatorProjection.latToTileY(snapshot.buildingLat, targetTileZ)
            val pTileX = WebMercatorProjection.lngToTileX(lng, targetTileZ)
            val pTileY = WebMercatorProjection.latToTileY(lat, targetTileZ)
            panX = (-((pTileX - bTileX) * targetTilePx).toFloat()).coerceIn(-160000f, 160000f)
            panY = (-((pTileY - bTileY) * targetTilePx).toFloat()).coerceIn(-160000f, 160000f)
        }

        // External zoom button commands
        LaunchedEffect(zoomCommandNonce) {
            if (zoomCommandNonce > 0 && zoomCommandDelta != 0f) {
                val oldZ = zoomLevel
                val newZ = (oldZ + zoomCommandDelta).coerceIn(11.5f, 18.8f)
                val factor = 2f.pow(newZ - oldZ)
                zoomLevel = newZ
                panX = (panX * factor).coerceIn(-160000f, 160000f)
                panY = (panY * factor).coerceIn(-160000f, 160000f)
            }
        }

        // Focus target (search result, cluster zoom, or selected directory pin)
        LaunchedEffect(focusRequestNonce) {
            if (focusRequestNonce <= 0) return@LaunchedEffect
            val latLng = focusLatLngTarget
            val targetPin = focusPinTarget
            when {
                latLng != null -> centerOnCoords(latLng.first, latLng.second, focusTargetZoom)
                targetPin?.latitude != null && targetPin.longitude != null ->
                    centerOnCoords(targetPin.latitude, targetPin.longitude, focusTargetZoom)
                else -> centerOnCoords(snapshot.buildingLat, snapshot.buildingLng, focusTargetZoom)
            }
        }

        // Follow / lock mode
        val myGpsPin = visiblePins.find { it.category == PresencePinCategory.MY_GPS }
        LaunchedEffect(followMode, myGpsPin?.latitude, myGpsPin?.longitude, snapshot.buildingLat, snapshot.buildingLng) {
            when (followMode) {
                MapFollowMode.BUILDING -> centerOnCoords(snapshot.buildingLat, snapshot.buildingLng)
                MapFollowMode.MY_GPS -> {
                    if (myGpsPin?.latitude != null && myGpsPin.longitude != null) {
                        centerOnCoords(myGpsPin.latitude, myGpsPin.longitude)
                    }
                }
                MapFollowMode.NONE -> Unit
            }
        }

        val anchorScreenX = widthPx / 2f + panX
        val anchorScreenY = heightPx / 2f + panY
        val anchorTileX = WebMercatorProjection.lngToTileX(snapshot.buildingLng, tileZ)
        val anchorTileY = WebMercatorProjection.latToTileY(snapshot.buildingLat, tileZ)

        // Report center lat/lng live when in crosshair building-picker mode
        val centerLat = remember(anchorScreenY, anchorTileY, tileZ, tileDisplayPx, heightPx) {
            val cTileY = anchorTileY + (heightPx / 2f - anchorScreenY) / tileDisplayPx
            WebMercatorProjection.tileYToLat(cTileY, tileZ)
        }
        val centerLng = remember(anchorScreenX, anchorTileX, tileZ, tileDisplayPx, widthPx) {
            val cTileX = anchorTileX + (widthPx / 2f - anchorScreenX) / tileDisplayPx
            WebMercatorProjection.tileXToLng(cTileX, tileZ)
        }
        LaunchedEffect(isPickerMode, centerLat, centerLng) {
            if (isPickerMode) {
                onCenterCoordsChanged(centerLat, centerLng)
            }
        }

        val worldTilesCount = 1 shl tileZ
        val minTileX = floor(anchorTileX + (0f - anchorScreenX) / tileDisplayPx).toInt()
        val maxTileX = floor(anchorTileX + (widthPx - anchorScreenX) / tileDisplayPx).toInt()
        val minTileY = floor(anchorTileY + (0f - anchorScreenY) / tileDisplayPx).toInt()
        val maxTileY = floor(anchorTileY + (heightPx - anchorScreenY) / tileDisplayPx).toInt()

        val visibleTiles = remember(tileZ, minTileX, maxTileX, minTileY, maxTileY, tileLayer) {
            buildList {
                for (tx in minTileX..maxTileX) {
                    val wrappedX = ((tx % worldTilesCount) + worldTilesCount) % worldTilesCount
                    for (ty in minTileY..maxTileY) {
                        if (ty in 0 until worldTilesCount) {
                            add(Triple(tx, ty, MapTileCoord(tileZ, wrappedX, ty, tileLayer)))
                        }
                    }
                }
            }
        }

        // Prefetch 1-tile ring around viewport for snappy panning
        val prefetchCoords = remember(tileZ, minTileX, maxTileX, minTileY, maxTileY, tileLayer) {
            buildList {
                for (tx in (minTileX - 1)..(maxTileX + 1)) {
                    val isEdgeX = tx == minTileX - 1 || tx == maxTileX + 1
                    val wrappedX = ((tx % worldTilesCount) + worldTilesCount) % worldTilesCount
                    for (ty in (minTileY - 1)..(maxTileY + 1)) {
                        val isEdgeY = ty == minTileY - 1 || ty == maxTileY + 1
                        if ((isEdgeX || isEdgeY) && ty in 0 until worldTilesCount) {
                            add(MapTileCoord(tileZ, wrappedX, ty, tileLayer))
                        }
                    }
                }
            }.distinct()
        }

        val uniqueCoords = remember(visibleTiles) { visibleTiles.map { it.third }.distinct() }

        LaunchedEffect(uniqueCoords, retryNonce, tileLayer) {
            val missing = uniqueCoords.filter { tileCache.getCachedBitmap(it) == null }
            if (missing.isEmpty()) {
                isLoadingTiles = false
                isOfflineTileState = false
                // Warm neighbors quietly
                coroutineScope {
                    prefetchCoords.take(8).forEach { p ->
                        if (tileCache.getCachedBitmap(p) == null) {
                            launch { tileCache.fetchTile(p) }
                        }
                    }
                }
                return@LaunchedEffect
            }
            isLoadingTiles = true
            var anyOfflineOrFailed = false
            var anyLoaded = false
            coroutineScope {
                missing.forEach { coord ->
                    launch {
                        val (bitmap, outcome) = tileCache.fetchTile(coord)
                        if (bitmap != null) {
                            anyLoaded = true
                            tileRevision++
                        } else if (outcome != MapTileLoadOutcome.LOADED) {
                            anyOfflineOrFailed = true
                        }
                    }
                }
            }
            isLoadingTiles = false
            val cachedNow = uniqueCoords.count { tileCache.getCachedBitmap(it) != null }
            isOfflineTileState = (cachedNow == 0) && anyOfflineOrFailed && !anyLoaded

            if (anyLoaded) {
                coroutineScope {
                    prefetchCoords.take(6).forEach { p ->
                        if (tileCache.getCachedBitmap(p) == null) {
                            launch { tileCache.fetchTile(p) }
                        }
                    }
                }
            }
        }

        val metersPerWorldPx = (40_075_016.686 * cos(Math.toRadians(snapshot.buildingLat))) /
            (worldTilesCount * tileDisplayPx)
        val radarGridStep = 140f * 2f.pow(zoomLevel - 16.0f)

        @Suppress("UNUSED_EXPRESSION")
        tileRevision

        val loadedVisibleCount = visibleTiles.count { (_, _, coord) -> tileCache.getCachedBitmap(coord) != null }

        // Spatial pin clustering
        val clusterRadiusPx = with(density) { 68.dp.toPx() }
        val projectedPins = visiblePins.map { pin ->
            val pLat = pin.latitude ?: snapshot.buildingLat
            val pLng = pin.longitude ?: snapshot.buildingLng
            val pTileX = WebMercatorProjection.lngToTileX(pLng, tileZ)
            val pTileY = WebMercatorProjection.latToTileY(pLat, tileZ)
            val rawX = anchorScreenX + ((pTileX - anchorTileX) * tileDisplayPx).toFloat()
            val rawY = anchorScreenY + ((pTileY - anchorTileY) * tileDisplayPx).toFloat()
            Triple(pin, rawX, rawY)
        }
        val clusteredItems = remember(projectedPins, selectedPinId, zoomLevel, clusterRadiusPx) {
            OnlineMapIntelligence.clusterPins(projectedPins, selectedPinId, zoomLevel, clusterRadiusPx)
        }

        // Compute route midpoint screen position for floating ETA badge
        val routeMidpoint = remember(activeRoute, anchorScreenX, anchorScreenY, anchorTileX, anchorTileY, tileZ, tileDisplayPx) {
            val pts = activeRoute?.points
            if (pts != null && pts.size >= 2) {
                val mid = pts[pts.size / 2]
                val mTileX = WebMercatorProjection.lngToTileX(mid.second, tileZ)
                val mTileY = WebMercatorProjection.latToTileY(mid.first, tileZ)
                Offset(
                    x = anchorScreenX + ((mTileX - anchorTileX) * tileDisplayPx).toFloat(),
                    y = anchorScreenY + ((mTileY - anchorTileY) * tileDisplayPx).toFloat()
                )
            } else null
        }

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(modifier = Modifier.fillMaxSize()) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Graceful offline vector street grid fallback
                    if (loadedVisibleCount < visibleTiles.size) {
                        val gridStep = radarGridStep.coerceIn(72f, 320f)
                        val offsetX = ((anchorScreenX % gridStep) + gridStep) % gridStep
                        val offsetY = ((anchorScreenY % gridStep) + gridStep) % gridStep

                        var x = offsetX - gridStep
                        while (x < size.width + gridStep) {
                            var y = offsetY - gridStep
                            while (y < size.height + gridStep) {
                                drawRoundRect(
                                    color = blockColor,
                                    topLeft = Offset(x + 12f, y + 12f),
                                    size = Size(
                                        (gridStep - 24f).coerceAtLeast(10f),
                                        (gridStep - 24f).coerceAtLeast(10f)
                                    ),
                                    cornerRadius = CornerRadius(14f, 14f)
                                )
                                y += gridStep
                            }
                            x += gridStep
                        }

                        var gx = offsetX
                        while (gx < size.width) {
                            drawLine(
                                color = roadColor,
                                start = Offset(gx, 0f),
                                end = Offset(gx, size.height),
                                strokeWidth = if (abs(gx - anchorScreenX) < 12f) 6f else 3f
                            )
                            gx += gridStep
                        }
                        var gy = offsetY
                        while (gy < size.height) {
                            drawLine(
                                color = roadColor,
                                start = Offset(0f, gy),
                                end = Offset(size.width, gy),
                                strokeWidth = if (abs(gy - anchorScreenY) < 12f) 6f else 3f
                            )
                            gy += gridStep
                        }
                    }

                    // Draw cached OSM / CARTO map tiles
                    val tileSideInt = ceil(tileDisplayPx).toInt() + 1
                    visibleTiles.forEach { (rawX, rawY, coord) ->
                        val bitmap = tileCache.getCachedBitmap(coord)
                        if (bitmap != null) {
                            val leftPx = anchorScreenX + ((rawX - anchorTileX) * tileDisplayPx).toFloat()
                            val topPx = anchorScreenY + ((rawY - anchorTileY) * tileDisplayPx).toFloat()
                            drawImage(
                                image = bitmap,
                                dstOffset = IntOffset(leftPx.roundToInt(), topPx.roundToInt()),
                                dstSize = IntSize(tileSideInt, tileSideInt)
                            )
                        }
                    }

                    // Soft radar distance rings around building anchor
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                    listOf(100f, 250f, 400f).forEach { ringMeters ->
                        val radiusPx = (ringMeters / metersPerWorldPx).toFloat()
                        if (radiusPx in 16f..(size.maxDimension * 1.8f)) {
                            drawCircle(
                                color = radarColor,
                                radius = radiusPx,
                                center = Offset(anchorScreenX, anchorScreenY),
                                style = Stroke(width = 2.2f, pathEffect = dashEffect)
                            )
                        }
                    }

                    // Real road route polyline (or fallback geodesic curve)
                    val route = activeRoute
                    if (!isPickerMode && route != null && route.points.size >= 2) {
                        val path = Path()
                        route.points.forEachIndexed { idx, (lat, lng) ->
                            val rTileX = WebMercatorProjection.lngToTileX(lng, tileZ)
                            val rTileY = WebMercatorProjection.latToTileY(lat, tileZ)
                            val sx = anchorScreenX + ((rTileX - anchorTileX) * tileDisplayPx).toFloat()
                            val sy = anchorScreenY + ((rTileY - anchorTileY) * tileDisplayPx).toFloat()
                            if (idx == 0) path.moveTo(sx, sy) else path.lineTo(sx, sy)
                        }
                        val routeColor = if (route.isRoadRoute) {
                            if (isDarkMap) Color(0xFF60A5FA) else primaryColor
                        } else {
                            if (isDarkMap) Color(0xFF93C5FD) else primaryColor.copy(alpha = 0.85f)
                        }
                        // Outer glow casing
                        drawPath(
                            path = path,
                            color = routeColor.copy(alpha = 0.25f),
                            style = Stroke(width = 16f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        // White / dark crisp inner border
                        drawPath(
                            path = path,
                            color = if (isDarkMap) Color(0xFF0F172A) else Color.White,
                            style = Stroke(width = 9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        // Active route line
                        drawPath(
                            path = path,
                            color = routeColor,
                            style = Stroke(
                                width = 5.5f,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                                pathEffect = if (route.isRoadRoute) null else PathEffect.dashPathEffect(floatArrayOf(18f, 12f), 0f)
                            )
                        )
                        // Destination pulse ring
                        drawCircle(
                            color = routeColor.copy(alpha = 0.22f),
                            radius = 28f,
                            center = Offset(anchorScreenX, anchorScreenY)
                        )
                    }
                }

                // Floating ETA pill at route midpoint
                val routeForBadge = activeRoute
                if (!isPickerMode && routeForBadge != null && routeMidpoint != null &&
                    routeMidpoint.x in 40f..(widthPx - 40f) &&
                    routeMidpoint.y in 90f..(heightPx - 120f)
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isDarkMap) Color(0xF01E293B) else primaryColor,
                            contentColor = Color.White,
                            border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.85f)),
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        x = (routeMidpoint.x - 62f).roundToInt().coerceIn(8, (widthPx - 160f).roundToInt().coerceAtLeast(8)),
                                        y = (routeMidpoint.y - 18f).roundToInt()
                                    )
                                }
                                .testTag("map_route_eta_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DirectionsCar,
                                    contentDescription = "زمان تخمینی رسیدن",
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "~${PersianDateUtil.formatInt(routeForBadge.etaMinutes)} دقیقه • ${DeviceLocationTracker.formatDistancePersian(routeForBadge.distanceMeters)}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Render individual pins & clustered bubbles
                if (!isPickerMode) {
                    clusteredItems.forEach { item ->
                        when (item) {
                            is MapClusterRenderItem.Single -> {
                                val pin = item.pin
                                val clampedX = item.screenX.coerceIn(48f, (widthPx - 48f).coerceAtLeast(48f))
                                val clampedY = item.screenY.coerceIn(80f, (heightPx - 90f).coerceAtLeast(80f))
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                    MapPinMarker(
                                        pin = pin,
                                        isSelected = pin.id == selectedPinId,
                                        isDarkMap = isDarkMap,
                                        onClick = { onSelectPin(pin) },
                                        modifier = Modifier
                                            .offset {
                                                IntOffset(
                                                    x = (clampedX - 58f).roundToInt(),
                                                    y = (clampedY - 52f).roundToInt()
                                                )
                                            }
                                            .testTag("map_pin_${pin.id}")
                                    )
                                }
                            }
                            is MapClusterRenderItem.Cluster -> {
                                val cx = item.screenX.coerceIn(36f, (widthPx - 36f).coerceAtLeast(36f))
                                val cy = item.screenY.coerceIn(80f, (heightPx - 90f).coerceAtLeast(80f))
                                val dominantColor = pinAccentColor(item.pins.first().category)
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                    MapClusterMarker(
                                        count = item.pins.size,
                                        accentColor = dominantColor,
                                        isDarkMap = isDarkMap,
                                        onClick = {
                                            if (zoomLevel < 17.5f) {
                                                centerOnCoords(item.centerLat, item.centerLng, (zoomLevel + 1.5f).coerceAtMost(18.2f))
                                            } else {
                                                onClusterClick(item.pins)
                                            }
                                        },
                                        modifier = Modifier
                                            .offset {
                                                IntOffset(
                                                    x = (cx - 27f).roundToInt(),
                                                    y = (cy - 27f).roundToInt()
                                                )
                                            }
                                            .testTag("map_cluster_${item.id}")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        MapStatusOverlayBadge(
            isLoadingTiles = isLoadingTiles,
            loadedVisibleCount = loadedVisibleCount,
            isOfflineTileState = isOfflineTileState,
            isDarkMap = isDarkMap,
            onRetry = { retryNonce++ },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = topBadgePadding)
        )

        if (loadedVisibleCount > 0) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isDarkMap) Color(0xCC111827) else MaterialTheme.colorScheme.surface.copy(alpha = 0.80f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 12.dp, bottom = bottomAttributionPadding)
            ) {
                Text(
                    text = tileLayer.attribution,
                    fontSize = 9.sp,
                    color = if (isDarkMap) Color(0xFFCBD5E1) else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}
