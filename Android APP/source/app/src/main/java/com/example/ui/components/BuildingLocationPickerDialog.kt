package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.util.DeviceLocationTracker
import com.example.util.LocationFetchResult
import com.example.util.MapTileCoord
import com.example.util.MapTileLoadOutcome
import com.example.util.OsmMapTileCache
import com.example.util.PersianDateUtil
import com.example.util.WebMercatorProjection
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sinh

private fun tileXToLng(tileX: Double, zoom: Int): Double {
    val n = (1 shl zoom).toDouble()
    return (tileX / n * 360.0 - 180.0).coerceIn(-180.0, 180.0)
}

private fun tileYToLat(tileY: Double, zoom: Int): Double {
    val n = (1 shl zoom).toDouble()
    val rad = atan(sinh(PI * (1.0 - 2.0 * tileY / n)))
    return Math.toDegrees(rad).coerceIn(-85.0511, 85.0511)
}

@Composable
fun BuildingLocationPickerDialog(
    initialLatitude: Double,
    initialLongitude: Double,
    title: String = "انتخاب لوکیشن ساختمان روی نقشه",
    onConfirm: (latitude: Double, longitude: Double) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val tileCache = remember(context) { OsmMapTileCache(context) }

    var centerLat by remember(initialLatitude) { mutableDoubleStateOf(initialLatitude) }
    var centerLng by remember(initialLongitude) { mutableDoubleStateOf(initialLongitude) }
    var zoomLevel by remember { mutableFloatStateOf(16.0f) }
    var tileRevision by remember { mutableIntStateOf(0) }
    var isFetchingGps by remember { mutableStateOf(false) }
    var gpsStatusNote by remember { mutableStateOf<String?>(null) }

    fun fetchMyGpsAndCenter() {
        isFetchingGps = true
        gpsStatusNote = null
        DeviceLocationTracker.requestCurrentLocation(context) { result ->
            isFetchingGps = false
            when (result) {
                is LocationFetchResult.Success -> {
                    centerLat = result.point.latitude
                    centerLng = result.point.longitude
                    zoomLevel = 17.0f
                    gpsStatusNote = "نقشه روی موقعیت واقعی GPS شما تنظیم شد."
                }
                is LocationFetchResult.Unavailable -> {
                    val last = result.lastKnown
                    if (last != null) {
                        centerLat = last.latitude
                        centerLng = last.longitude
                        gpsStatusNote = "آخرین موقعیت ثبت‌شده دستگاه اعمال شد."
                    } else {
                        gpsStatusNote = "سیگنال GPS دریافت نشد؛ نقشه را با دست جابه‌جا کنید."
                    }
                }
                LocationFetchResult.LocationServicesDisabled -> {
                    gpsStatusNote = "مکان‌یاب گوشی خاموش است."
                }
                LocationFetchResult.PermissionDenied -> {
                    gpsStatusNote = "دسترسی مکان داده نشد؛ می‌توانید با لمس و کشیدن نقشه موقعیت را انتخاب کنید."
                }
            }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.any { it } || DeviceLocationTracker.hasLocationPermission(context)) {
            fetchMyGpsAndCenter()
        } else {
            gpsStatusNote = "برای پرش خودکار به مکان فعلی، دسترسی GPS را مجاز کنید."
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "نقشه را بکشید یا روی نقطه موردنظر بزنید تا پین قرمز دقیقاً روی درب ساختمان قرار بگیرد.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val bgColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                val roadColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                val blockColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(bgColor)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                        .clipToBounds()
                        .testTag("location_picker_map_canvas")
                ) {
                    val density = LocalDensity.current
                    val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                    val heightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
                    val tileZ = zoomLevel.roundToInt().coerceIn(12, 18)
                    val baseTilePx = with(density) { 240.dp.toPx() }
                    val tileDisplayPx = (baseTilePx * 2f.pow(zoomLevel - tileZ)).coerceAtLeast(96f)
                    val worldTilesCount = 1 shl tileZ

                    val anchorTileX = WebMercatorProjection.lngToTileX(centerLng, tileZ)
                    val anchorTileY = WebMercatorProjection.latToTileY(centerLat, tileZ)
                    val halfW = widthPx / 2f
                    val halfH = heightPx / 2f

                    val minTileX = floor(anchorTileX - halfW / tileDisplayPx).toInt()
                    val maxTileX = floor(anchorTileX + halfW / tileDisplayPx).toInt()
                    val minTileY = floor(anchorTileY - halfH / tileDisplayPx).toInt()
                    val maxTileY = floor(anchorTileY + halfH / tileDisplayPx).toInt()

                    val visibleTiles = remember(tileZ, minTileX, maxTileX, minTileY, maxTileY) {
                        buildList {
                            for (tx in minTileX..maxTileX) {
                                val wrappedX = ((tx % worldTilesCount) + worldTilesCount) % worldTilesCount
                                for (ty in minTileY..maxTileY) {
                                    if (ty in 0 until worldTilesCount) {
                                        add(Triple(tx, ty, MapTileCoord(tileZ, wrappedX, ty)))
                                    }
                                }
                            }
                        }
                    }

                    val uniqueCoords = remember(visibleTiles) { visibleTiles.map { it.third }.distinct() }
                    LaunchedEffect(uniqueCoords) {
                        val missing = uniqueCoords.filter { tileCache.getCachedBitmap(it) == null }
                        if (missing.isEmpty()) return@LaunchedEffect
                        coroutineScope {
                            missing.forEach { coord ->
                                launch {
                                    val (bitmap, outcome) = tileCache.fetchTile(coord)
                                    if (bitmap != null && outcome == MapTileLoadOutcome.LOADED) {
                                        tileRevision++
                                    }
                                }
                            }
                        }
                    }

                    @Suppress("UNUSED_EXPRESSION")
                    tileRevision
                    val loadedVisibleCount = visibleTiles.count { (_, _, coord) -> tileCache.getCachedBitmap(coord) != null }

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(tileZ, tileDisplayPx) {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        if (zoom != 1f) {
                                            val deltaZoom = ln(zoom.toDouble()).toFloat() / ln(2.0).toFloat()
                                            zoomLevel = (zoomLevel + deltaZoom).coerceIn(12.0f, 18.5f)
                                        }
                                        if (pan != Offset.Zero) {
                                            val curTX = WebMercatorProjection.lngToTileX(centerLng, tileZ)
                                            val curTY = WebMercatorProjection.latToTileY(centerLat, tileZ)
                                            centerLng = tileXToLng(curTX - pan.x / tileDisplayPx, tileZ)
                                            centerLat = tileYToLat(curTY - pan.y / tileDisplayPx, tileZ)
                                        }
                                    }
                                }
                                .pointerInput(tileZ, tileDisplayPx, widthPx, heightPx) {
                                    detectTapGestures { offset ->
                                        val curTX = WebMercatorProjection.lngToTileX(centerLng, tileZ)
                                        val curTY = WebMercatorProjection.latToTileY(centerLat, tileZ)
                                        centerLng = tileXToLng(curTX + (offset.x - widthPx / 2f) / tileDisplayPx, tileZ)
                                        centerLat = tileYToLat(curTY + (offset.y - heightPx / 2f) / tileDisplayPx, tileZ)
                                    }
                                }
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                if (loadedVisibleCount < visibleTiles.size) {
                                    val gridStep = 120f
                                    val offX = ((halfW % gridStep) + gridStep) % gridStep
                                    val offY = ((halfH % gridStep) + gridStep) % gridStep
                                    var x = offX - gridStep
                                    while (x < size.width + gridStep) {
                                        var y = offY - gridStep
                                        while (y < size.height + gridStep) {
                                            drawRoundRect(
                                                color = blockColor,
                                                topLeft = Offset(x + 10f, y + 10f),
                                                size = Size(gridStep - 20f, gridStep - 20f),
                                                cornerRadius = CornerRadius(12f, 12f)
                                            )
                                            y += gridStep
                                        }
                                        x += gridStep
                                    }
                                    var gx = offX
                                    while (gx < size.width) {
                                        drawLine(roadColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = if (abs(gx - halfW) < 10f) 5f else 2.5f)
                                        gx += gridStep
                                    }
                                    var gy = offY
                                    while (gy < size.height) {
                                        drawLine(roadColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = if (abs(gy - halfH) < 10f) 5f else 2.5f)
                                        gy += gridStep
                                    }
                                }

                                val tileSideInt = ceil(tileDisplayPx).toInt() + 1
                                visibleTiles.forEach { (rawX, rawY, coord) ->
                                    val bitmap = tileCache.getCachedBitmap(coord)
                                    if (bitmap != null) {
                                        val leftPx = halfW + ((rawX - anchorTileX) * tileDisplayPx).toFloat()
                                        val topPx = halfH + ((rawY - anchorTileY) * tileDisplayPx).toFloat()
                                        drawImage(
                                            image = bitmap,
                                            dstOffset = IntOffset(leftPx.roundToInt(), topPx.roundToInt()),
                                            dstSize = IntSize(tileSideInt, tileSideInt)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Fixed center building pin marker
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = "نشانگر موقعیت ساختمان",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(42.dp)
                            .padding(bottom = 14.dp)
                    )

                    if (loadedVisibleCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(6.dp)
                        ) {
                            Text(
                                text = "© OpenStreetMap",
                                fontSize = 9.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        MapControlIconButton(
                            icon = Icons.Default.Add,
                            contentDescription = "بزرگ‌نمایی",
                            onClick = { zoomLevel = (zoomLevel + 0.7f).coerceAtMost(18.5f) },
                            tag = "picker_zoom_in"
                        )
                        MapControlIconButton(
                            icon = Icons.Default.Remove,
                            contentDescription = "کوچک‌نمایی",
                            onClick = { zoomLevel = (zoomLevel - 0.7f).coerceAtLeast(12.0f) },
                            tag = "picker_zoom_out"
                        )
                        MapControlIconButton(
                            icon = Icons.Default.MyLocation,
                            contentDescription = "موقعیت GPS فعلی من",
                            onClick = {
                                if (DeviceLocationTracker.hasLocationPermission(context)) {
                                    fetchMyGpsAndCenter()
                                } else {
                                    permLauncher.launch(DeviceLocationTracker.FOREGROUND_PERMISSIONS)
                                }
                            },
                            tag = "picker_my_gps"
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Text(
                            text = PersianDateUtil.toPersianDigits(
                                String.format(Locale.US, "مختصات انتخابی: %.5f , %.5f", centerLat, centerLng)
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("location_picker_coords_label")
                        )
                        if (isFetchingGps) {
                            Text("در حال دریافت سیگنال GPS واقعی...", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        } else if (!gpsStatusNote.isNullOrBlank()) {
                            Text(gpsStatusNote.orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(centerLat, centerLng) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("location_picker_confirm_button")
            ) {
                Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("تأیید این موقعیت")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("انصراف")
            }
        }
    )
}
