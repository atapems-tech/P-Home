package com.example.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * مدیریت کاملاً محلی (فقط روی دستگاه) تصویر پس‌زمینه سفارشی کاربر.
 * این فایل‌ها در حافظه داخلی اختصاصی اپلیکیشن ذخیره می‌شوند و هرگز به سرور یا فضای ابری ارسال نمی‌شوند.
 */
object LocalBackgroundImageStorage {

    private const val DIR_NAME = "local_appearance"
    private const val FILE_PREFIX = "custom_bg_"
    private const val MAX_IMPORT_DIMENSION_PX = 1600
    private const val JPEG_QUALITY = 88

    fun storageDir(context: Context): File = File(context.filesDir, DIR_NAME)

    suspend fun importBackgroundImage(context: Context, sourceUri: Uri): String? =
        withContext(Dispatchers.IO) {
            try {
                val resolver = context.contentResolver
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(sourceUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                } ?: return@withContext null

                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

                val orientation = try {
                    resolver.openInputStream(sourceUri)?.use { stream ->
                        ExifInterface(stream).getAttributeInt(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL
                        )
                    } ?: ExifInterface.ORIENTATION_NORMAL
                } catch (_: Exception) {
                    ExifInterface.ORIENTATION_NORMAL
                }

                val sampleSize = calculateInSampleSize(
                    bounds.outWidth,
                    bounds.outHeight,
                    MAX_IMPORT_DIMENSION_PX
                )
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val rawBitmap = resolver.openInputStream(sourceUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return@withContext null

                val oriented = rotateBitmapIfNeeded(rawBitmap, orientation)
                val finalBitmap = scaleDownIfNeeded(oriented, MAX_IMPORT_DIMENSION_PX)

                val dir = storageDir(context).apply { mkdirs() }
                val targetFile = File(dir, "$FILE_PREFIX${System.currentTimeMillis()}.jpg")
                FileOutputStream(targetFile).use { out ->
                    finalBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                }

                // حذف فایل‌های قبلی پس‌زمینه برای جلوگیری از اشغال حافظه گوشی
                dir.listFiles()?.forEach { file ->
                    if (file.name.startsWith(FILE_PREFIX) && file.absolutePath != targetFile.absolutePath) {
                        runCatching { file.delete() }
                    }
                }

                targetFile.absolutePath
            } catch (_: Exception) {
                null
            }
        }

    fun deleteBackgroundImage(context: Context, path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val dir = storageDir(context).canonicalFile
            val target = File(path).canonicalFile
            if (target.parentFile == dir && target.exists()) {
                target.delete()
            }
        }
    }

    fun decodeSampledBitmap(path: String, maxDimensionPx: Int = 1280): Bitmap? {
        if (path.isBlank()) return null
        val file = File(path)
        if (!file.exists() || !file.isFile || !file.canRead()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val opts = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimensionPx)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(path, opts)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * بلور سریع نرم‌افزاری برای نسخه‌های قدیمی‌تر اندروید (API 24 تا 30) که Modifier.blur را پشتیبانی نمی‌کنند.
     */
    fun applyFastBlur(source: Bitmap, blurDp: Float): Bitmap {
        val clamped = blurDp.coerceIn(
            UiAppearanceSettings.MIN_BACKGROUND_BLUR_DP,
            UiAppearanceSettings.MAX_BACKGROUND_BLUR_DP
        )
        if (clamped < 0.5f) return source

        val downscale = (1f + clamped / 5f).coerceIn(1.25f, 6.5f)
        val scaledW = (source.width / downscale).roundToInt().coerceAtLeast(16)
        val scaledH = (source.height / downscale).roundToInt().coerceAtLeast(16)
        val small = Bitmap.createScaledBitmap(source, scaledW, scaledH, true)
        val radius = (clamped / 3.2f).roundToInt().coerceIn(1, 10)
        return stackBoxBlur(small, radius)
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        val largest = max(width, height)
        while ((largest / inSampleSize) > maxDim * 1.4f) {
            inSampleSize *= 2
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        val targetW = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private fun rotateBitmapIfNeeded(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun stackBoxBlur(input: Bitmap, radius: Int): Bitmap {
        val w = input.width
        val h = input.height
        val pix = IntArray(w * h)
        input.getPixels(pix, 0, w, 0, 0, w, h)
        val temp = IntArray(w * h)
        val window = radius * 2 + 1

        // ۲ گذر افقی و عمودی برای بلور یکنواخت و روان
        repeat(2) {
            // گذر افقی
            for (y in 0 until h) {
                var rSum = 0
                var gSum = 0
                var bSum = 0
                val rowOffset = y * w
                for (i in -radius..radius) {
                    val px = pix[rowOffset + i.coerceIn(0, w - 1)]
                    rSum += (px ushr 16) and 0xFF
                    gSum += (px ushr 8) and 0xFF
                    bSum += px and 0xFF
                }
                for (x in 0 until w) {
                    temp[rowOffset + x] = (0xFF shl 24) or
                        ((rSum / window) shl 16) or
                        ((gSum / window) shl 8) or
                        (bSum / window)
                    val outIdx = rowOffset + (x - radius).coerceIn(0, w - 1)
                    val inIdx = rowOffset + (x + radius + 1).coerceIn(0, w - 1)
                    val pOut = pix[outIdx]
                    val pIn = pix[inIdx]
                    rSum += ((pIn ushr 16) and 0xFF) - ((pOut ushr 16) and 0xFF)
                    gSum += ((pIn ushr 8) and 0xFF) - ((pOut ushr 8) and 0xFF)
                    bSum += (pIn and 0xFF) - (pOut and 0xFF)
                }
            }
            // گذر عمودی
            for (x in 0 until w) {
                var rSum = 0
                var gSum = 0
                var bSum = 0
                for (i in -radius..radius) {
                    val px = temp[i.coerceIn(0, h - 1) * w + x]
                    rSum += (px ushr 16) and 0xFF
                    gSum += (px ushr 8) and 0xFF
                    bSum += px and 0xFF
                }
                for (y in 0 until h) {
                    pix[y * w + x] = (0xFF shl 24) or
                        ((rSum / window) shl 16) or
                        ((gSum / window) shl 8) or
                        (bSum / window)
                    val outIdx = (y - radius).coerceIn(0, h - 1) * w + x
                    val inIdx = (y + radius + 1).coerceIn(0, h - 1) * w + x
                    val pOut = temp[outIdx]
                    val pIn = temp[inIdx]
                    rSum += ((pIn ushr 16) and 0xFF) - ((pOut ushr 16) and 0xFF)
                    gSum += ((pIn ushr 8) and 0xFF) - ((pOut ushr 8) and 0xFF)
                    bSum += (pIn and 0xFF) - (pOut and 0xFF)
                }
            }
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }
}
