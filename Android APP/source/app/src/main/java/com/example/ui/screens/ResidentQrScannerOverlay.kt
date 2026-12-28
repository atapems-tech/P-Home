package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BrandPrimary
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning

/**
 * Draws a dark semi-transparent camera overlay with a rounded transparent viewfinder box,
 * corner brackets, and animated scanning laser line.
 */
@Composable
internal fun ScannerViewfinderOverlay(
    laserColor: Color,
    isSuccess: Boolean = false,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "laser_transition")
    val laserProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "laser_progress"
    )

    BoxWithConstraints(modifier = modifier) {
        val boxSizeDp = 270.dp
        val cornerLengthDp = 32.dp
        val cornerStrokeDp = 4.dp
        val cornerRadiusDp = 18.dp

        Canvas(modifier = Modifier.fillMaxSize()) {
            val canvasWidth = size.width
            val canvasHeight = size.height
            val boxSizePx = boxSizeDp.toPx()
            val left = (canvasWidth - boxSizePx) / 2f
            val top = (canvasHeight - boxSizePx) / 2.2f
            val right = left + boxSizePx
            val bottom = top + boxSizePx

            val cornerLength = cornerLengthDp.toPx()
            val cornerStroke = cornerStrokeDp.toPx()
            val cornerRadius = cornerRadiusDp.toPx()

            val overlayPath = Path().apply {
                addRect(Rect(0f, 0f, canvasWidth, canvasHeight))
                addRoundRect(RoundRect(rect = Rect(left, top, right, bottom), cornerRadius = CornerRadius(cornerRadius, cornerRadius)))
                fillType = PathFillType.EvenOdd
            }
            drawPath(path = overlayPath, color = Color.Black.copy(alpha = 0.55f))

            drawRoundRect(
                color = if (isSuccess) StatusSuccess else Color.White.copy(alpha = 0.25f),
                topLeft = Offset(left, top),
                size = Size(boxSizePx, boxSizePx),
                cornerRadius = CornerRadius(cornerRadius, cornerRadius),
                style = Stroke(width = if (isSuccess) 3.dp.toPx() else 1.5.dp.toPx())
            )

            if (isSuccess) {
                drawRoundRect(
                    color = StatusSuccess.copy(alpha = 0.2f),
                    topLeft = Offset(left, top),
                    size = Size(boxSizePx, boxSizePx),
                    cornerRadius = CornerRadius(cornerRadius, cornerRadius)
                )
            }

            val cornerColor = if (isSuccess) StatusSuccess else laserColor

            drawLine(cornerColor, Offset(left + cornerRadius, top), Offset(left + cornerLength, top), cornerStroke, cap = StrokeCap.Round)
            drawLine(cornerColor, Offset(left, top + cornerRadius), Offset(left, top + cornerLength), cornerStroke, cap = StrokeCap.Round)
            drawLine(cornerColor, Offset(right - cornerRadius, top), Offset(right - cornerLength, top), cornerStroke, cap = StrokeCap.Round)
            drawLine(cornerColor, Offset(right, top + cornerRadius), Offset(right, top + cornerLength), cornerStroke, cap = StrokeCap.Round)
            drawLine(cornerColor, Offset(left + cornerRadius, bottom), Offset(left + cornerLength, bottom), cornerStroke, cap = StrokeCap.Round)
            drawLine(cornerColor, Offset(left, bottom - cornerRadius), Offset(left, bottom - cornerLength), cornerStroke, cap = StrokeCap.Round)
            drawLine(cornerColor, Offset(right - cornerRadius, bottom), Offset(right - cornerLength, bottom), cornerStroke, cap = StrokeCap.Round)
            drawLine(cornerColor, Offset(right, bottom - cornerRadius), Offset(right, bottom - cornerLength), cornerStroke, cap = StrokeCap.Round)

            val laserY = top + (boxSizePx * laserProgress)
            val laserBrush = Brush.horizontalGradient(
                colors = listOf(
                    laserColor.copy(alpha = 0f),
                    laserColor.copy(alpha = 0.9f),
                    Color.White,
                    laserColor.copy(alpha = 0.9f),
                    laserColor.copy(alpha = 0f)
                ),
                startX = left + 10.dp.toPx(),
                endX = right - 10.dp.toPx()
            )
            drawLine(
                brush = laserBrush,
                start = Offset(left + 8.dp.toPx(), laserY),
                end = Offset(right - 8.dp.toPx(), laserY),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(top = 340.dp, start = 32.dp, end = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.Black.copy(alpha = 0.65f),
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isSuccess) Icons.Default.CheckCircle else Icons.Default.Timer,
                        contentDescription = null,
                        tint = if (isSuccess) StatusSuccess else StatusWarning,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isSuccess) "کد QR مدیر با موفقیت شناسایی شد" else "کد دعوت دارای اعتبار ۲۴ ساعته است",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                }
            }

            Text(
                text = "کد QR تولید شده توسط مدیر را درون کادر فوق بگیرید",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Clean permission rationale screen on the dark camera canvas with accessible request action.
 */
@Composable
internal fun CameraPermissionRationale(
    onRequestPermission: () -> Unit,
    onManualEntryClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = CircleShape,
            color = BrandPrimary.copy(alpha = 0.2f),
            modifier = Modifier.size(90.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = null,
                    tint = BrandPrimary,
                    modifier = Modifier.size(46.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "دسترسی به دوربین الزامی است",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "جهت اسکن کد QR دعوت ۲۴ ساعته تولید شده توسط مدیر ساختمان و فعال‌سازی حساب واحد مسکونی، نیاز به اجازه استفاده از دوربین دستگاه است.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.8f),
            textAlign = TextAlign.Center,
            lineHeight = 24.sp,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(30.dp))

        Button(
            onClick = onRequestPermission,
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .height(52.dp)
                .testTag("btn_request_camera_permission"),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(imageVector = Icons.Default.CameraAlt, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("اجازه دسترسی به دوربین", fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedButton(
            onClick = onManualEntryClick,
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .height(52.dp)
                .testTag("btn_permission_manual_fallback"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
        ) {
            Icon(imageVector = Icons.Default.Keyboard, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("ورود دستی با متن یا الصاق کد")
        }
    }
}
