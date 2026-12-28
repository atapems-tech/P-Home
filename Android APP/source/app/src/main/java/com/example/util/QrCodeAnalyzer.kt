package com.example.util

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.util.EnumMap

/**
 * CameraX [ImageAnalysis.Analyzer] that extracts Y-plane luminance from camera frames,
 * rotates according to sensor rotation degree, and decodes QR codes using the ZXing core library.
 */
class QrCodeAnalyzer(
    private val onQrCodeScanned: (String) -> Unit
) : ImageAnalysis.Analyzer {

    private val reader = MultiFormatReader().apply {
        val hints = EnumMap<DecodeHintType, Any>(DecodeHintType::class.java).apply {
            put(DecodeHintType.POSSIBLE_FORMATS, listOf(BarcodeFormat.QR_CODE))
            put(DecodeHintType.CHARACTER_SET, "UTF-8")
            put(DecodeHintType.TRY_HARDER, java.lang.Boolean.TRUE)
        }
        setHints(hints)
    }

    @Volatile
    private var isScanningEnabled = true

    fun setScanningEnabled(enabled: Boolean) {
        isScanningEnabled = enabled
    }

    override fun analyze(imageProxy: ImageProxy) {
        if (!isScanningEnabled) {
            imageProxy.close()
            return
        }

        try {
            val yPlane = imageProxy.planes[0]
            val width = imageProxy.width
            val height = imageProxy.height
            val rowStride = yPlane.rowStride
            val buffer = yPlane.buffer
            buffer.rewind()

            val rawYData = ByteArray(width * height)
            if (rowStride == width) {
                buffer.get(rawYData, 0, width * height)
            } else {
                for (row in 0 until height) {
                    buffer.position(row * rowStride)
                    buffer.get(rawYData, row * width, width)
                }
            }

            val rotationDegrees = imageProxy.imageInfo.rotationDegrees
            val (orientedData, orientedWidth, orientedHeight) = when (rotationDegrees) {
                90 -> Triple(rotate90(rawYData, width, height), height, width)
                180 -> Triple(rotate180(rawYData), width, height)
                270 -> Triple(rotate270(rawYData, width, height), height, width)
                else -> Triple(rawYData, width, height)
            }

            val source = PlanarYUVLuminanceSource(
                orientedData,
                orientedWidth,
                orientedHeight,
                0, 0,
                orientedWidth,
                orientedHeight,
                false
            )

            val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
            try {
                val result = reader.decodeWithState(binaryBitmap)
                val qrText = result.text
                if (!qrText.isNullOrBlank()) {
                    onQrCodeScanned(qrText)
                }
            } catch (_: NotFoundException) {
                // Normal when no barcode in frame
            } catch (e: Exception) {
                // Ignore transient frame decoding errors
            } finally {
                reader.reset()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            imageProxy.close()
        }
    }

    private fun rotate90(data: ByteArray, width: Int, height: Int): ByteArray {
        val rotated = ByteArray(data.size)
        var i = 0
        for (x in 0 until width) {
            for (y in height - 1 downTo 0) {
                rotated[i++] = data[y * width + x]
            }
        }
        return rotated
    }

    private fun rotate270(data: ByteArray, width: Int, height: Int): ByteArray {
        val rotated = ByteArray(data.size)
        var i = 0
        for (x in width - 1 downTo 0) {
            for (y in 0 until height) {
                rotated[i++] = data[y * width + x]
            }
        }
        return rotated
    }

    private fun rotate180(data: ByteArray): ByteArray {
        val rotated = ByteArray(data.size)
        val size = data.size
        for (i in 0 until size) {
            rotated[size - 1 - i] = data[i]
        }
        return rotated
    }
}
