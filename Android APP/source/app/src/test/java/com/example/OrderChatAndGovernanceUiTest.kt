package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.PaymentReceiptEntity
import com.example.data.repository.OrderChatMessage
import com.example.data.repository.OrderChatStore
import com.example.data.security.AccessEntitlement
import com.example.data.security.DataAccessPolicyEngine
import com.example.data.security.DataAccessPolicyEngine.RegistrationFeeStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class OrderChatAndGovernanceUiTest {

    @Test
    fun `order chat masks Iranian mobile and landline numbers in latin and persian digits`() {
        val (latinMasked, latinFlag) = OrderChatStore.detectAndMaskPhoneNumbers(
            "سلام لطفا به 09123456789 زنگ بزنید"
        )
        assertTrue(latinFlag)
        assertFalse(latinMasked.contains("09123456789"))
        assertTrue(latinMasked.contains(OrderChatStore.REDACTED_PHONE_PLACEHOLDER))

        val (persianMasked, persianFlag) = OrderChatStore.detectAndMaskPhoneNumbers(
            "شماره من ۰۹۱۷-۱۲۳-۴۵۶۷ هست"
        )
        assertTrue(persianFlag)
        assertFalse(persianMasked.contains("۰۹۱۷"))
        assertTrue(persianMasked.contains(OrderChatStore.REDACTED_PHONE_PLACEHOLDER))

        val (intlMasked, intlFlag) = OrderChatStore.detectAndMaskPhoneNumbers(
            "تماس +98 912 345 6789"
        )
        assertTrue(intlFlag)
        assertFalse(intlMasked.contains("912"))

        val (landlineMasked, landlineFlag) = OrderChatStore.detectAndMaskPhoneNumbers(
            "تلفن کارگاه 021-88776655"
        )
        assertTrue(landlineFlag)
        assertFalse(landlineMasked.contains("88776655"))

        val (cleanText, cleanFlag) = OrderChatStore.detectAndMaskPhoneNumbers(
            "ساعت ۱۰ صبح واحد ۴ با مبلغ 500000 تومان هماهنگ است"
        )
        assertFalse(cleanFlag)
        assertEquals("ساعت ۱۰ صبح واحد ۴ با مبلغ 500000 تومان هماهنگ است", cleanText)
    }

    @Test
    fun `order chat store persists isolates by building and merges remote messages`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val store = OrderChatStore(app)
        store.loadForBuilding("bld-chat-a")

        val sent1 = store.sendMessage(
            buildingId = "bld-chat-a",
            orderId = "ord-1",
            senderRole = "RESIDENT",
            senderName = "ساکن واحد ۲",
            rawBody = "لطفا ساعت ۱۷ تشریف بیاورید 09121112233",
            timestamp = 1_000L
        )
        assertNotNull(sent1)
        assertTrue(sent1!!.containsRedactedPhone)
        assertFalse(sent1.body.contains("09121112233"))

        store.sendMessage(
            buildingId = "bld-chat-a",
            orderId = "ord-2",
            senderRole = "MANAGER",
            senderName = "مدیر",
            rawBody = "هماهنگ شد",
            timestamp = 2_000L
        )

        assertEquals(1, store.messagesForOrder("bld-chat-a", "ord-1").size)
        assertEquals(1, store.messageCountForOrder("ord-1"))
        assertEquals(0, store.messagesForOrder("bld-chat-b", "ord-1").size)

        store.mergeRemoteMessages(
            buildingId = "bld-chat-a",
            remoteMessages = listOf(
                OrderChatMessage(
                    id = "om_remote_1",
                    buildingId = "bld-chat-a",
                    orderId = "ord-1",
                    senderRole = "TECHNICIAN",
                    senderName = "تکنسین رضایی",
                    body = "در مسیر هستم",
                    timestamp = 1_500L
                )
            )
        )
        val merged = store.messagesForOrder("bld-chat-a", "ord-1")
        assertEquals(2, merged.size)
        assertEquals("در مسیر هستم", merged.last().body)

        store.clearSessionCache()
        assertEquals(0, store.messagesFlow.value.size)
        store.loadForBuilding("bld-chat-a")
        assertEquals(2, store.messageCountForOrder("ord-1"))
    }

    @Test
    fun `registration fee status distinguishes unpaid pending and approved states`() {
        val unitId = "u-status-1"
        assertEquals(
            RegistrationFeeStatus.UNPAID,
            DataAccessPolicyEngine.evaluateRegistrationFeeStatus(unitId, emptyMap(), emptyList())
        )

        val pendingReceipt = PaymentReceiptEntity(
            id = "p-reg-pending",
            buildingId = "bld-1",
            unitId = unitId,
            unitNumber = 1,
            residentName = "ساکن",
            amount = 500_000L,
            trackingNumber = "12345",
            paymentDate = "1404/10/01",
            status = "Pending",
            paymentMethod = DataAccessPolicyEngine.PAYMENT_METHOD_REGISTRATION_FEE,
            note = DataAccessPolicyEngine.REGISTRATION_FEE_NOTE_TAG
        )
        assertEquals(
            RegistrationFeeStatus.PENDING_REVIEW,
            DataAccessPolicyEngine.evaluateRegistrationFeeStatus(unitId, emptyMap(), listOf(pendingReceipt))
        )

        val approvedEntitlement = mapOf(
            unitId to AccessEntitlement(unitId = unitId, registrationFeePaid = true, approvedBy = "مدیر")
        )
        assertEquals(
            RegistrationFeeStatus.APPROVED,
            DataAccessPolicyEngine.evaluateRegistrationFeeStatus(unitId, approvedEntitlement, listOf(pendingReceipt))
        )
    }
}
