package com.example.ui.components

import androidx.camera.core.CameraControl
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.ui.theme.BrandPrimary
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.util.QrCodeAnalyzer
import java.util.concurrent.Executors

@Composable
internal fun ManagerCameraPreviewBox(
    lifecycleOwner: LifecycleOwner,
    useFrontCamera: Boolean,
    isFlashlightOn: Boolean,
    onToggleFlashlight: () -> Unit,
    onToggleCameraFacing: () -> Unit,
    onCameraControlReady: (CameraControl) -> Unit,
    onQrDetected: (String) -> Unit
) {
    // Intentional dark viewfinder surface and bright emerald laser reticle for contrast over live camera feed
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(260.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { ctx ->
                val previewView = PreviewView(ctx).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }
                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                cameraProviderFuture.addListener({
                    try {
                        val cameraProvider = cameraProviderFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = previewView.surfaceProvider
                        }
                        val analyzer = QrCodeAnalyzer(onQrDetected)
                        val imageAnalysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                            .also { it.setAnalyzer(Executors.newSingleThreadExecutor(), analyzer) }
                        val selector = if (useFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                        cameraProvider.unbindAll()
                        val camera = cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, imageAnalysis)
                        onCameraControlReady(camera.cameraControl)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }, ContextCompat.getMainExecutor(ctx))
                previewView
            },
            modifier = Modifier.fillMaxSize()
        )

        val infiniteTransition = rememberInfiniteTransition(label = "laser_transition")
        val laserProgress by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(animation = tween(1800, easing = LinearEasing), repeatMode = RepeatMode.Reverse),
            label = "laser_anim"
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val boxSize = kotlin.math.min(w, h) * 0.72f
            val left = (w - boxSize) / 2f
            val top = (h - boxSize) / 2f
            val rect = Rect(left, top, left + boxSize, top + boxSize)

            drawPath(
                path = Path().apply {
                    addRect(Rect(0f, 0f, w, h))
                    addRoundRect(RoundRect(rect, CornerRadius(16.dp.toPx(), 16.dp.toPx())))
                },
                color = Color.Black.copy(alpha = 0.5f),
                blendMode = BlendMode.SrcOver
            )

            val cornerLength = 28.dp.toPx()
            val strokeWidth = 3.5.dp.toPx()
            val cornerColor = StatusSuccess

            drawLine(cornerColor, Offset(rect.left, rect.top), Offset(rect.left + cornerLength, rect.top), strokeWidth)
            drawLine(cornerColor, Offset(rect.left, rect.top), Offset(rect.left, rect.top + cornerLength), strokeWidth)
            drawLine(cornerColor, Offset(rect.right, rect.top), Offset(rect.right - cornerLength, rect.top), strokeWidth)
            drawLine(cornerColor, Offset(rect.right, rect.top), Offset(rect.right, rect.top + cornerLength), strokeWidth)
            drawLine(cornerColor, Offset(rect.left, rect.bottom), Offset(rect.left + cornerLength, rect.bottom), strokeWidth)
            drawLine(cornerColor, Offset(rect.left, rect.bottom), Offset(rect.left, rect.bottom - cornerLength), strokeWidth)
            drawLine(cornerColor, Offset(rect.right, rect.bottom), Offset(rect.right - cornerLength, rect.bottom), strokeWidth)
            drawLine(cornerColor, Offset(rect.right, rect.bottom), Offset(rect.right, rect.bottom - cornerLength), strokeWidth)

            val laserY = rect.top + (rect.height * laserProgress)
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(Color.Transparent, StatusSuccess, Color.White, StatusSuccess, Color.Transparent)
                ),
                start = Offset(rect.left + 8.dp.toPx(), laserY),
                end = Offset(rect.right - 8.dp.toPx(), laserY),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        Row(
            modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.6f)) {
                IconButton(onClick = onToggleFlashlight, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = if (isFlashlightOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                        contentDescription = "چراغ قوه",
                        tint = if (isFlashlightOn) StatusWarning else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.6f)) {
                IconButton(onClick = onToggleCameraFacing, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Default.FlipCameraAndroid,
                        contentDescription = "چرخش دوربین",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun ManagerCameraPermissionCard(onRequestPermission: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.CameraAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
            Text(text = "جهت اسکن بارکد، دسترسی به دوربین الزامی است.", style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            Button(onClick = onRequestPermission, shape = RoundedCornerShape(10.dp)) {
                Text("اعطای مجوز دوربین")
            }
        }
    }
}

@Composable
internal fun ScannedVerificationResultCard(
    result: ScannedAccessVerificationResult,
    entryLoggedSuccessMessage: String?,
    onLogResidentEntry: (unitNumber: Int, residentName: String) -> Unit,
    onLogVisitorEntry: (unitNumber: Int, visitorName: String, passCode: String) -> Unit
) {
    when (result) {
        is ScannedAccessVerificationResult.ResidentVerified -> {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(2.dp, StatusSuccess),
                modifier = Modifier.fillMaxWidth().testTag("card_resident_verified")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(28.dp))
                        Column {
                            Text(text = "احراز هویت موفق: ساکن مجتمع", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = StatusSuccess)
                            Text(text = "کد دسترسی اختصاصی Firestore معتبر است", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            VerificationDetailRow("نام ساکن:", result.data.residentName)
                            VerificationDetailRow("شماره واحد:", "واحد ${result.data.unitNumber}")
                            val debt = result.unit?.currentDebt ?: 0L
                            VerificationDetailRow(
                                "وضعیت شارژ:",
                                if (debt <= 0L) "تسویه کامل (بدون بدهی)" else "$debt تومان بدهکار",
                                if (debt <= 0L) StatusSuccess else StatusError
                            )
                        }
                    }

                    if (entryLoggedSuccessMessage != null) {
                        Surface(shape = RoundedCornerShape(10.dp), color = StatusSuccessContainer, modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = OnStatusSuccessContainer)
                                Text(text = entryLoggedSuccessMessage, color = OnStatusSuccessContainer, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    } else {
                        Button(
                            onClick = { onLogResidentEntry(result.data.unitNumber, result.data.residentName) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("btn_log_resident_entry")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("تأیید و ثبت ورود ساکن در ترددها")
                        }
                    }
                }
            }
        }

        is ScannedAccessVerificationResult.VisitorVerified -> {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(2.dp, BrandPrimary),
                modifier = Modifier.fillMaxWidth().testTag("card_visitor_verified")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Groups, contentDescription = null, tint = BrandPrimary, modifier = Modifier.size(28.dp))
                        Column {
                            Text(text = "مجوز تردد مراجع / مهمان", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = BrandPrimary)
                            Text(text = result.data.remainingTimeFormatted(), style = MaterialTheme.typography.labelSmall, color = StatusSuccess)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            VerificationDetailRow("نام مراجع:", result.data.visitorName)
                            VerificationDetailRow("واحد میزبان:", "واحد ${result.data.unitNumber}")
                            VerificationDetailRow("علت مراجعه:", result.data.purpose)
                            VerificationDetailRow("کد تردد:", result.data.passCode, BrandPrimary)
                        }
                    }

                    if (entryLoggedSuccessMessage != null) {
                        Surface(shape = RoundedCornerShape(10.dp), color = StatusSuccessContainer, modifier = Modifier.fillMaxWidth()) {
                            Text(text = entryLoggedSuccessMessage, color = OnStatusSuccessContainer, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(10.dp))
                        }
                    } else {
                        Button(
                            onClick = { onLogVisitorEntry(result.data.unitNumber, result.data.visitorName, result.data.passCode) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("btn_log_visitor_entry")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("تأیید و ثبت ورود مراجع")
                        }
                    }
                }
            }
        }

        is ScannedAccessVerificationResult.BuildingInviteVerified -> {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(2.dp, if (result.isExpired) StatusError else BrandPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (result.isExpired) "کد دعوت منقضی شده است!" else "کد دعوت معتبر مجتمع",
                        fontWeight = FontWeight.Bold,
                        color = if (result.isExpired) StatusError else BrandPrimary
                    )
                    Text("مجتمع: ${result.buildingName}")
                    Text("توکن امنیتی: ${result.token}")
                }
            }
        }

        is ScannedAccessVerificationResult.InvalidCode -> {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(2.dp, StatusError),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = StatusError)
                        Text(text = "کد شناسایی نامعتبر", fontWeight = FontWeight.Bold, color = StatusError)
                    }
                    Text(text = result.errorMessage, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun VerificationDetailRow(label: String, value: String, valueColor: Color = MaterialTheme.colorScheme.onSurface) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Bold, color = valueColor)
    }
}
