package com.example.util

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.util.EnumMap

/**
 * Utility for generating high-quality QR code Bitmaps using ZXing core library.
 * Supports configurable dimensions, colors, error correction, and expired styling.
 */
object QrCodeGenerator {

    /**
     * Generates a square QR Code [Bitmap] from the specified [content].
     *
     * @param content String data to encode into the QR code
     * @param sizePx Pixel dimension for width and height (default: 512)
     * @param foregroundColor ARGB color int for dark modules (default: Black)
     * @param backgroundColor ARGB color int for light background (default: White)
     * @param margin Margin in modules around the QR matrix (default: 1)
     * @return [Bitmap] representing the QR code, or null if encoding fails.
     */
    fun generateQrBitmap(
        content: String,
        sizePx: Int = 512,
        foregroundColor: Int = Color.BLACK,
        backgroundColor: Int = Color.WHITE,
        margin: Int = 1
    ): Bitmap? {
        if (content.isBlank()) return null
        return try {
            val hints = EnumMap<EncodeHintType, Any>(EncodeHintType::class.java).apply {
                put(EncodeHintType.CHARACTER_SET, "UTF-8")
                put(EncodeHintType.MARGIN, margin)
                put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M)
            }

            val bitMatrix = QRCodeWriter().encode(
                content,
                BarcodeFormat.QR_CODE,
                sizePx,
                sizePx,
                hints
            )

            val width = bitMatrix.width
            val height = bitMatrix.height
            val pixels = IntArray(width * height)

            for (y in 0 until height) {
                val offset = y * width
                for (x in 0 until width) {
                    pixels[offset + x] = if (bitMatrix.get(x, y)) foregroundColor else backgroundColor
                }
            }

            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
            bitmap
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}

/**
 * Remembered helper for Jetpack Compose UI that caches the generated QR bitmap
 * until payload content or expired state changes.
 */
@Composable
fun rememberQrBitmap(
    content: String,
    sizePx: Int = 512,
    isExpired: Boolean = false
): Bitmap? {
    return remember(content, sizePx, isExpired) {
        if (content.isBlank()) null
        else {
            val fgColor = if (isExpired) Color.argb(255, 110, 110, 110) else Color.argb(255, 20, 25, 35)
            QrCodeGenerator.generateQrBitmap(
                content = content,
                sizePx = sizePx,
                foregroundColor = fgColor,
                backgroundColor = Color.WHITE,
                margin = 2
            )
        }
    }
}
