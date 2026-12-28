package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("P-Home", appName)
  }

  @Test
  fun `zxing qr code generator produces non-null bitmap from real building data`() {
    val relay = com.example.data.sync.StoreAndForwardRelay()
    val qrPayload = relay.generateInvitationQr(
        buildingId = "bld-nilufar-001",
        buildingName = "مجتمع مسکونی نیلوفر",
        token = "NILUFAR-SYNC-88",
        validDurationMillis = com.example.data.sync.StoreAndForwardRelay.ONE_DAY_MILLIS
    )

    val bitmap = com.example.util.QrCodeGenerator.generateQrBitmap(
        content = qrPayload,
        sizePx = 256
    )

    org.junit.Assert.assertNotNull("ZXing Bitmap should not be null", bitmap)
    assertEquals(256, bitmap!!.width)
    assertEquals(256, bitmap.height)
    org.junit.Assert.assertFalse(bitmap.isRecycled)
  }

  @Test
  fun `zxing qr code generator handles blank content gracefully`() {
    val bitmap = com.example.util.QrCodeGenerator.generateQrBitmap(
        content = "",
        sizePx = 256
    )
    org.junit.Assert.assertNull("Blank content should return null", bitmap)
  }
}
