package com.example

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.AppDatabase
import com.example.data.model.AnnouncementEntity
import com.example.data.model.BuildingEntity
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.UnitEntity
import com.example.data.model.VisitorLogEntity
import com.example.data.repository.BuildingRepository
import com.example.data.security.AuthPreferences
import com.example.data.sync.DefaultCloudBuildingService
import com.example.data.sync.FirestoreSyncSummary
import com.example.data.sync.RoomFirestoreSyncService
import com.example.data.sync.StoreAndForwardRelay
import com.example.data.sync.SyncManager
import com.example.ui.components.NewAnnouncementDialog
import com.example.ui.screens.ManagerAnnouncementsScreen
import com.example.ui.screens.ResidentDashboardScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.BuildingOperationsHelper
import com.example.util.AnnouncementNotificationHelper
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AnnouncementAndNotificationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var syncScope: CoroutineScope
    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var authPreferences: AuthPreferences
    private lateinit var repository: BuildingRepository

    private val stubFirestoreSync = object : RoomFirestoreSyncService {
        override suspend fun performFullSync(buildingId: String): FirestoreSyncSummary =
            FirestoreSyncSummary(buildingId = buildingId)
        override suspend fun syncResidents(buildingId: String): Pair<Int, Int> = 0 to 0
        override suspend fun syncVisitorLogs(buildingId: String): Pair<Int, Int> = 0 to 0
        override suspend fun syncUnits(buildingId: String): Int = 0
        override suspend fun syncPayments(buildingId: String): Int = 0
        override suspend fun syncExpenses(buildingId: String): Int = 0
        override suspend fun syncTickets(buildingId: String): Int = 0
        override suspend fun syncAnnouncements(buildingId: String): Int = 0
        override suspend fun syncBuildingInfo(buildingId: String): Boolean = true
        override fun observeFirestoreResidents(buildingId: String): Flow<List<ResidentInfoEntity>> = emptyFlow()
        override fun observeFirestoreVisitorLogs(buildingId: String): Flow<List<VisitorLogEntity>> = emptyFlow()
    }

    @Before
    fun setup() {
        syncScope = CoroutineScope(SupervisorJob() + testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("building_manager_auth_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setProjectId("parmis-test-project")
                    .setApplicationId("1:123456789:android:abcdef123456")
                    .setApiKey("AIzaSyDummyTestKeyForRobolectric000")
                    .build()
            )
        }
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(Runnable::run)
            .setTransactionExecutor(Runnable::run)
            .build()
        authPreferences = AuthPreferences(context)
        val dao = database.buildingDao()
        val relay = StoreAndForwardRelay()
        repository = BuildingRepository(
            dao = dao,
            relay = relay,
            authPreferences = authPreferences,
            syncManager = SyncManager(
                buildingDao = dao,
                residentDao = dao,
                visitorLogDao = dao,
                cloudService = DefaultCloudBuildingService(relay),
                relay = relay,
                scope = syncScope,
                ioDispatcher = testDispatcher
            ),
            firestoreSyncService = stubFirestoreSync
        )
    }

    @After
    fun tearDown() {
        syncScope.cancel()
        database.close()
    }

    @Test
    fun announcementHelperCreatesChannelDispatchesOsNotificationAndTracksDedup() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        val normal = AnnouncementEntity(
            id = "a_norm",
            buildingId = "b1",
            title = "اطلاعیه عمومی",
            content = "جلسه آخر ماه",
            priority = "NORMAL",
            publishDate = "1405/09/25",
            targetScope = AnnouncementNotificationHelper.SCOPE_ALL
        )
        assertFalse(AnnouncementNotificationHelper.isInstantPushEnabled(normal))

        val urgent = AnnouncementEntity(
            id = "a_urg",
            buildingId = "b1",
            title = "قطعی آب ساختمان",
            content = "از ساعت ۱۴ تا ۱۶ آب قطع است.",
            priority = "CRITICAL",
            displayRange = "قطعی و تعمیرات • ۱۴ تا ۱۶",
            publishDate = "1405/09/25",
            targetScope = AnnouncementNotificationHelper.SCOPE_ALL_INSTANT_PUSH,
            updatedAt = 1700000001000L
        )
        assertTrue(AnnouncementNotificationHelper.isInstantPushEnabled(urgent))
        assertEquals(
            "قطعی و تعمیرات • ۱۴ تا ۱۶",
            AnnouncementNotificationHelper.buildDisplayRange("قطعی و تعمیرات", "۱۴ تا ۱۶")
        )

        val dispatched = AnnouncementNotificationHelper.showAnnouncementNotification(
            context = app,
            buildingName = "برج پارمیس",
            announcement = urgent,
            notificationId = 9001
        )
        assertTrue(dispatched)

        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = Shadows.shadowOf(nm)
        val channel = nm.getNotificationChannel(AnnouncementNotificationHelper.CHANNEL_ID)
        assertNotNull(channel)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, channel.importance)

        val posted = shadowNm.getNotification(9001)
        assertNotNull(posted)
        val contentTitle = posted.extras.getString(android.app.Notification.EXTRA_TITLE).orEmpty()
        assertTrue(contentTitle.contains("قطعی آب ساختمان"))

        val pendingIntent = posted.contentIntent
        assertNotNull(pendingIntent)
        val launchedIntent = Shadows.shadowOf(pendingIntent).savedIntent
        assertEquals(
            AnnouncementNotificationHelper.TAB_ANNOUNCEMENTS,
            launchedIntent.getStringExtra(AnnouncementNotificationHelper.EXTRA_OPEN_RESIDENT_TAB)
        )

        val dedupKey = AnnouncementNotificationHelper.buildAnnouncementNotificationKey(urgent)
        assertFalse(dedupKey in authPreferences.getNotifiedAnnouncementKeys())
        authPreferences.markAnnouncementNotified(dedupKey)
        assertTrue(dedupKey in authPreferences.getNotifiedAnnouncementKeys())
        authPreferences.resetForEmptyDatabase()
        assertTrue(authPreferences.getNotifiedAnnouncementKeys().isEmpty())
    }

    @Test
    fun publishAnnouncementPersistsInstantPushScopeAndDisplayRange() = runTest {
        var capturedMessage = ""
        var publishedEntity: AnnouncementEntity? = null
        val opsHelper = BuildingOperationsHelper(
            repository = repository,
            scope = this,
            onMessage = { capturedMessage = it }
        )

        opsHelper.publishAnnouncement(
            buildingId = "b_test",
            title = "سرویس دوره‌ای آسانسور",
            content = "آسانسور شرقی فردا صبح سرویس می‌شود.",
            priority = "IMPORTANT",
            displayRange = "قطعی و تعمیرات • فردا ۹ تا ۱۱",
            sendInstantNotification = true,
            onPublished = { publishedEntity = it }
        )
        advanceUntilIdle()

        assertNotNull(publishedEntity)
        assertEquals(AnnouncementNotificationHelper.SCOPE_ALL_INSTANT_PUSH, publishedEntity?.targetScope)
        assertEquals("قطعی و تعمیرات • فردا ۹ تا ۱۱", publishedEntity?.displayRange)
        assertTrue(capturedMessage.contains("اعلان فوری"))

        val stored = repository.allAnnouncements.first()
        assertEquals(1, stored.size)
        assertEquals("سرویس دوره‌ای آسانسور", stored.first().title)
        assertEquals(AnnouncementNotificationHelper.SCOPE_ALL_INSTANT_PUSH, stored.first().targetScope)
    }

    @Test
    fun newAnnouncementDialogCapturesCategoryPriorityRangeAndInstantToggle() {
        var submittedTitle = ""
        var submittedContent = ""
        var submittedPriority = ""
        var submittedRange = ""
        var submittedInstant = false

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    NewAnnouncementDialog(
                        onDismiss = {},
                        onSubmit = { t, c, p, r, instant ->
                            submittedTitle = t
                            submittedContent = c
                            submittedPriority = p
                            submittedRange = r
                            submittedInstant = instant
                        }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("announcement_title_input").performScrollTo().performTextInput("قطعی برق پارکینگ")
        composeTestRule.onNodeWithTag("announcement_category_MAINTENANCE_OUTAGE").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("announcement_priority_CRITICAL").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("announcement_display_range_input").performScrollTo().performTextInput("امروز ۱۴ تا ۱۶")
        composeTestRule.onNodeWithTag("announcement_content_input").performScrollTo().performTextInput("بابت تعمیرات تابلو برق پارکینگ")
        composeTestRule.onNodeWithTag("btn_submit_announcement").performClick()

        assertEquals("قطعی برق پارکینگ", submittedTitle)
        assertEquals("CRITICAL", submittedPriority)
        assertEquals("قطعی و تعمیرات • امروز ۱۴ تا ۱۶", submittedRange)
        assertEquals("بابت تعمیرات تابلو برق پارکینگ", submittedContent)
        assertTrue(submittedInstant)
    }

    @Test
    fun managerAnnouncementsScreenShowsPublishBannerInstantBadgeAndResendAction() {
        val announcements = listOf(
            AnnouncementEntity(
                id = "a1",
                buildingId = "b1",
                title = "جلسه مجمع عمومی",
                content = "حضور همه مالکین الزامی است.",
                priority = "CRITICAL",
                publishDate = "1405/09/20",
                displayRange = "جلسه و مصوبات • جمعه ساعت ۱۰",
                targetScope = AnnouncementNotificationHelper.SCOPE_ALL_INSTANT_PUSH
            )
        )
        var resendClickedId = ""
        var newClicked = false

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    ManagerAnnouncementsScreen(
                        announcements = announcements,
                        onNewAnnouncementClick = { newClicked = true },
                        onDeleteAnnouncement = {},
                        isReadOnly = false,
                        onResendAnnouncementNotification = { resendClickedId = it.id }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("manager_publish_announcement_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_announcements_screen_new").performClick()
        assertTrue(newClicked)

        composeTestRule.onNodeWithTag("announcement_instant_badge_a1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_resend_announcement_notif_a1").performScrollTo().performClick()
        assertEquals("a1", resendClickedId)
    }

    @Test
    fun residentDashboardDisplaysImportantNewsBannerAndOpensFullBoard() {
        val building = BuildingEntity(
            id = "b1",
            name = "مجتمع پارمیس",
            address = "تهران",
            totalUnits = 10,
            managerPhone = "09120000000"
        )
        val unit = UnitEntity(
            id = "u1",
            buildingId = "b1",
            unitNumber = 1,
            floorNumber = 1,
            residentName = "سارا احمدی",
            residentPhone = "09120000001",
            areaSqm = 100.0,
            membershipStatus = "Active"
        )
        val announcements = listOf(
            AnnouncementEntity(
                id = "a_urgent",
                buildingId = "b1",
                title = "هشدار تعمیر آسانسور",
                content = "آسانسور بلوک غربی از ساعت ۱۵ به مدت ۲ ساعت متوقف می‌شود.",
                priority = "CRITICAL",
                publishDate = "1405/09/25",
                displayRange = "قطعی و تعمیرات • ۱۵ تا ۱۷",
                targetScope = AnnouncementNotificationHelper.SCOPE_ALL_INSTANT_PUSH
            )
        )
        var viewAllClicked = false

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    ResidentDashboardScreen(
                        building = building,
                        currentUnit = unit,
                        allUnits = listOf(unit),
                        payments = emptyList(),
                        tickets = emptyList(),
                        announcements = announcements,
                        isManagerOnline = true,
                        lastSyncTimestamp = 1700000000000L,
                        onSelectUnit = {},
                        onNewPaymentClick = {},
                        onNewTicketClick = {},
                        onViewAllPayments = {},
                        onViewAllTickets = {},
                        formatCurrency = { "%,d تومان".format(it) },
                        formatMonthlyCharge = { "%,d تومان".format(1_000_000L) },
                        onViewAllAnnouncements = { viewAllClicked = true }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("resident_important_news_banner").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("هشدار تعمیر آسانسور", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_resident_view_all_announcements").performClick()
        assertTrue(viewAllClicked)
    }
}
