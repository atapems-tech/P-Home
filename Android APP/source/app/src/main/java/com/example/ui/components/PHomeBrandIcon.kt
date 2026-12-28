package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R

/**
 * آیکون رسمی و یکپارچه برند P-Home در تمام صفحات، نوار بالا، ریل ناوبری، ورود و تنظیمات اولیه.
 * همیشه از نسخه باکیفیت و بدون حاشیه [R.drawable.phome_icon_2026] استفاده می‌کند.
 */
@Composable
fun PHomeBrandIcon(
    size: Dp,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(size * 0.26f),
    contentDescription: String? = "P-Home",
    borderWidth: Dp = 0.8.dp,
    borderColor: Color = Color.White.copy(alpha = 0.16f)
) {
    val clippedModifier = modifier
        .size(size)
        .clip(shape)
        .then(
            if (borderWidth > 0.dp) {
                Modifier.border(width = borderWidth, color = borderColor, shape = shape)
            } else {
                Modifier
            }
        )

    Image(
        painter = painterResource(id = R.drawable.phome_icon_2026),
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = clippedModifier
    )
}
