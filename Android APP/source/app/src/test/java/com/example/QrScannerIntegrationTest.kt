package com.example

import android.graphics.Bitmap
import com.example.data.sync.StoreAndForwardRelay
import com.example.util.QrCodeGenerator
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.EnumMap

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class QrScannerIntegrationTest {

    private val relay = StoreAndForwardRelay()

    @Test
    fun testGenerateAndDecodeQrCodeWithZxing() {
        val buildingId = "bld-nilufar-001"
        val buildingName = "مجتمع مسکونی نیلوفر"
        val token = "SECURE-SYNC-TOKEN-42"
        val now = System.currentTimeMillis()
        val expiresAt = now + StoreAndForwardRelay.ONE_DAY_MILLIS

        // 1. Generate manager invitation QR string
        val originalPayload = relay.generateInvitationQr(buildingId, buildingName, token, StoreAndForwardRelay.ONE_DAY_MILLIS)
        assertTrue(originalPayload.startsWith("BUILDING_INVITE"))

        // 2. Generate Bitmap using ZXing
        val bitmap: Bitmap? = QrCodeGenerator.generateQrBitmap(
            content = originalPayload,
            sizePx = 256
        )
        assertNotNull("Generated QR bitmap must not be null", bitmap)
        assertEquals(256, bitmap!!.width)
        assertEquals(256, bitmap.height)

        // 3. Decode Bitmap using ZXing MultiFormatReader
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        val source = RGBLuminanceSource(width, height, pixels)
        val binaryBitmap = BinaryBitmap(HybridBinarizer(source))

        val hints = EnumMap<DecodeHintType, Any>(DecodeHintType::class.java).apply {
            put(DecodeHintType.POSSIBLE_FORMATS, listOf(BarcodeFormat.QR_CODE))
            put(DecodeHintType.CHARACTER_SET, "UTF-8")
        }

        val reader = MultiFormatReader().apply { setHints(hints) }
        val decodedResult = reader.decode(binaryBitmap)

        assertNotNull(decodedResult)
        assertEquals(originalPayload, decodedResult.text)

        // 4. Parse scanned invitation with StoreAndForwardRelay
        val parsed = relay.parseInvitationQr(decodedResult.text)
        assertTrue(parsed.isValid)
        assertFalse(parsed.isExpired)
        assertEquals(buildingId, parsed.buildingId)
        assertEquals(buildingName, parsed.buildingName)
        assertEquals(token, parsed.securityToken)
        assertTrue(parsed.expiresAt > System.currentTimeMillis())
    }

    @Test
    fun testExpiredManagerQrCodeIsRejected() {
        val buildingId = "bld-nilufar-001"
        val buildingName = "مجتمع مسکونی نیلوفر"
        val token = "EXPIRED-TOKEN-123"
        val past = System.currentTimeMillis() - 100000L

        val expiredPayload = "BUILDING_INVITE|$buildingId|$buildingName|$token|${past - 86400000L}|$past"

        val parsed = relay.parseInvitationQr(expiredPayload)
        assertFalse(parsed.isValid)
        assertTrue(parsed.isExpired)
        assertNotNull(parsed.errorMessage)
        assertTrue(parsed.errorMessage!!.contains("منقضی") || parsed.errorMessage!!.contains("پایان"))
    }
}
