package com.example

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.data.sync.OfflineSyncQueueStore
import com.example.data.sync.QueuedSyncOpType
import com.example.ui.components.SyncErrorTopBanner
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class FullSystemSyncTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Application

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        OfflineSyncQueueStore.clearAllForTest(context)
    }

    @Test
    fun offlineQueueEnforcesLastWriteWinsPerDocumentPath() {
        OfflineSyncQueueStore.enqueue(
            context = context,
            buildingId = "bld-1",
            domain = "تنظیمات مالی",
            relativeDocPath = "settings/finance_policy",
            opType = QueuedSyncOpType.MERGE_SET,
            payload = mapOf("bankName" to "بانک ملی", "updatedAt" to 2000L),
            clientUpdatedAt = 2000L
        )
        assertEquals(1, OfflineSyncQueueStore.getPendingOps(context, "bld-1").size)
        assertEquals(1, OfflineSyncQueueStore.pendingCount.value)

        // Older stale update must NOT overwrite newer queued update
        OfflineSyncQueueStore.enqueue(
            context = context,
            buildingId = "bld-1",
            domain = "تنظیمات مالی",
            relativeDocPath = "settings/finance_policy",
            opType = QueuedSyncOpType.MERGE_SET,
            payload = mapOf("bankName" to "بانک قدیمی", "updatedAt" to 1000L),
            clientUpdatedAt = 1000L
        )
        val afterStale = OfflineSyncQueueStore.getPendingOps(context, "bld-1").single()
        assertEquals(2000L, afterStale.clientUpdatedAt)
        assertTrue(afterStale.payloadJson.contains("بانک ملی"))

        // Newer update MUST overwrite previous queued update
        OfflineSyncQueueStore.enqueue(
            context = context,
            buildingId = "bld-1",
            domain = "تنظیمات مالی",
            relativeDocPath = "settings/finance_policy",
            opType = QueuedSyncOpType.MERGE_SET,
            payload = mapOf("bankName" to "بانک سامان", "updatedAt" to 5000L),
            clientUpdatedAt = 5000L
        )
        val afterNewer = OfflineSyncQueueStore.getPendingOps(context, "bld-1").single()
        assertEquals(5000L, afterNewer.clientUpdatedAt)
        assertTrue(afterNewer.payloadJson.contains("بانک سامان"))
    }

    @Test
    fun offlineQueueJsonRoundTripPreservesNestedMapsAndLists() {
        val original = mapOf<String, Any?>(
            "title" to "اطلاعیه تست",
            "isPinned" to true,
            "targetFloors" to listOf(1, 2, 4),
            "readByUnitIds" to mapOf("unit-1" to 123456L, "unit-2" to 789000L)
        )
        val json = OfflineSyncQueueStore.mapToJsonObject(original)
        val decoded = OfflineSyncQueueStore.jsonObjectToMap(json)

        assertEquals("اطلاعیه تست", decoded["title"])
        assertEquals(true, decoded["isPinned"])
        assertEquals(listOf(1, 2, 4), decoded["targetFloors"])
        @Suppress("UNCHECKED_CAST")
        val reads = decoded["readByUnitIds"] as Map<String, Any?>
        assertEquals(123456L, (reads["unit-1"] as Number).toLong())
        assertEquals(789000L, (reads["unit-2"] as Number).toLong())
    }

    @Test
    fun realtimeErrorReportingIgnoresUnauthenticatedAndFormatsRealErrors() {
        OfflineSyncQueueStore.reportRealtimeError("سفارش‌ها", "UNAUTHENTICATED: not signed in")
        assertNull(OfflineSyncQueueStore.activeSyncError.value)

        OfflineSyncQueueStore.reportRealtimeError("پرداخت‌ها", "PERMISSION_DENIED: missing rule")
        val err = OfflineSyncQueueStore.activeSyncError.value.orEmpty()
        assertTrue(err.contains("پرداخت‌ها"))
        assertTrue(err.contains("عدم مجوز"))

        OfflineSyncQueueStore.clearSyncError()
        assertNull(OfflineSyncQueueStore.activeSyncError.value)
    }

    @Test
    fun syncErrorTopBannerIsHiddenWhenHealthyAndShowsActionsOnRealError() {
        var retried = false
        var dismissed = false
        val errorState = androidx.compose.runtime.mutableStateOf<String?>(null)

        composeTestRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    SyncErrorTopBanner(
                        errorMessage = errorState.value,
                        onRetry = { retried = true },
                        onDismiss = { dismissed = true }
                    )
                }
            }
        }
        composeTestRule.onNodeWithTag("sync_error_top_banner").assertDoesNotExist()

        composeTestRule.runOnIdle {
            errorState.value = "اختلال ارتباط با سرور ابری"
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("sync_error_top_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sync_error_retry_button").performClick()
        assertTrue(retried)
        composeTestRule.onNodeWithTag("sync_error_dismiss_button").performClick()
        assertTrue(dismissed)
    }
}
