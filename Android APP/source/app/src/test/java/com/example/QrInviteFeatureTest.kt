package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.AppDatabase
import com.example.data.model.BuildingConfigEntity
import com.example.data.model.BuildingEntity
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.VisitorLogEntity
import com.example.data.repository.BuildingRepository
import com.example.data.security.AuthPreferences
import com.example.data.sync.DefaultCloudBuildingService
import com.example.data.sync.FirestoreSyncSummary
import com.example.data.sync.RoomFirestoreSyncService
import com.example.data.sync.StoreAndForwardRelay
import com.example.data.sync.SyncManager
import com.example.ui.viewmodel.BuildingViewModel
import com.example.ui.viewmodel.UserRole
import com.example.util.QrCodeGenerator
import com.example.util.QrShareHelper
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.EnumMap

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class QrInviteFeatureTest {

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
        Dispatchers.setMain(testDispatcher)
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
        Dispatchers.resetMain()
    }

    @Test
    fun `web invite link and deep link encode building instance and round-trip through ZXing QR`() {
        val relay = StoreAndForwardRelay()
        val buildingId = "bld-golestan-404"
        val buildingName = "مجتمع گلستان"
        val token = relay.generateUniqueInviteToken(buildingId)
        val payload = relay.generateInvitationQr(buildingId, buildingName, token, validDays = 3)
        val parsedFromPayload = relay.parseInvitationQr(payload)

        assertTrue(parsedFromPayload.isValid)
        assertTrue(parsedFromPayload.inviteCode.startsWith("PARMIS-GOLE-"))
        assertTrue(parsedFromPayload.inviteLink.startsWith("parmishome://invite?"))
        assertTrue(parsedFromPayload.webInviteLink.startsWith(StoreAndForwardRelay.INVITE_WEB_BASE_URL))

        // Encode webInviteLink as QR bitmap and decode back
        val bitmap = QrCodeGenerator.generateQrBitmap(parsedFromPayload.webInviteLink, sizePx = 384)
        assertNotNull(bitmap)
        val width = bitmap!!.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        val source = RGBLuminanceSource(width, height, pixels)
        val reader = MultiFormatReader().apply {
            setHints(EnumMap<DecodeHintType, Any>(DecodeHintType::class.java).apply {
                put(DecodeHintType.POSSIBLE_FORMATS, listOf(BarcodeFormat.QR_CODE))
                put(DecodeHintType.CHARACTER_SET, "UTF-8")
            })
        }
        val decodedText = reader.decode(BinaryBitmap(HybridBinarizer(source))).text
        assertEquals(parsedFromPayload.webInviteLink, decodedText)

        // Parse both HTTPS link and custom scheme deep link
        val fromWeb = relay.parseInvitationQr(decodedText)
        assertTrue(fromWeb.isValid)
        assertEquals(buildingId, fromWeb.buildingId)
        assertEquals(buildingName, fromWeb.buildingName)
        assertEquals(token, fromWeb.securityToken)
        assertEquals(parsedFromPayload.inviteCode, fromWeb.inviteCode)

        val fromAppLink = relay.parseInvitationQr(parsedFromPayload.inviteLink)
        assertTrue(fromAppLink.isValid)
        assertEquals(buildingId, fromAppLink.buildingId)

        // Short invite code lookup against active payload
        val fromShortCode = relay.parseInvitationQr(parsedFromPayload.inviteCode, payload)
        assertTrue(fromShortCode.isValid)
        assertEquals(buildingId, fromShortCode.buildingId)
    }

    @Test
    fun `expired invite link and mismatched invite code are rejected`() {
        val relay = StoreAndForwardRelay()
        val past = System.currentTimeMillis() - 500_000L
        val expiredUrl = relay.buildShareableInviteUrl(
            buildingId = "bld-nilufar-001",
            buildingName = "مجتمع نیلوفر",
            token = "PM-NILU-EXPD11",
            generatedAt = past - StoreAndForwardRelay.ONE_DAY_MILLIS,
            expiresAt = past
        )

        val expiredParsed = relay.parseInvitationQr(expiredUrl)
        assertFalse(expiredParsed.isValid)
        assertTrue(expiredParsed.isExpired)

        val unknownShort = relay.parseInvitationQr("PARMIS-NILU-999999", null)
        assertFalse(unknownShort.isValid)
    }

    @Test
    fun `manager QR regeneration produces unique invite codes, handles deep links, and activates resident unit`() = runTest {
        val dao = database.buildingDao()
        val building = BuildingEntity(
            id = "bld-yas-101",
            name = "برج یاس",
            address = "خیابان فرشته",
            totalUnits = 12,
            managerPhone = "09121112233"
        )
        dao.insertOrUpdateBuilding(building)
        dao.insertOrUpdateBuildingConfig(
            BuildingConfigEntity(
                id = "primary_building",
                buildingName = "برج یاس",
                address = "خیابان فرشته",
                totalUnits = 12
            )
        )

        val viewModel = BuildingViewModel(repository)

        val firstQr = viewModel.getOrGenerateManagerQr(forceRegenerate = true, validDays = 1)
        val secondQr = viewModel.getOrGenerateManagerQr(forceRegenerate = true, validDays = 7)

        assertEquals("bld-yas-101", secondQr.buildingId)
        assertEquals(7, secondQr.validDays)
        assertNotEquals(firstQr.inviteCode, secondQr.inviteCode)
        assertNotEquals(firstQr.webInviteLink, secondQr.webInviteLink)

        // Deep link queuing preserves current role while queuing valid signed invite input
        viewModel.handleInviteDeepLink(secondQr.webInviteLink)
        assertEquals(UserRole.MANAGER, viewModel.currentRole.value)
        assertEquals(secondQr.webInviteLink, viewModel.pendingInviteInput.value)

        // Process resident activation via short invite code (sets Pending until manager approval)
        viewModel.processResidentFirstLoginWithQr(
            qrContent = secondQr.inviteCode,
            unitNumber = 5,
            residentName = "آرش رحیمی",
            phone = "09123334455"
        )

        val createdUnit = dao.getUnitByNumber(5)
        assertNotNull(createdUnit)
        assertEquals("آرش رحیمی", createdUnit!!.residentName)
        assertEquals("Pending", createdUnit.membershipStatus)
        assertEquals("bld-yas-101", createdUnit.buildingId)
        assertEquals("bld-yas-101_unit_5", createdUnit.id)
        assertTrue(authPreferences.isResidentQrActivated(createdUnit.id))

        val logs = dao.getAuditLogsFlow().first()
        assertTrue(logs.any { it.actionType == "QR_REGENERATED" && it.buildingId == "bld-yas-101" })
        assertTrue(logs.any { it.actionType == "RESIDENT_QR_FIRST_LOGIN" && it.buildingId == "bld-yas-101" })

        viewModel.consumePendingInviteInput()
        assertNull(viewModel.pendingInviteInput.value)
    }

    @Test
    fun `qr share helper writes shareable PNG card to cacheDir`() {
        val relay = StoreAndForwardRelay()
        val link = relay.buildShareableInviteUrl(
            buildingId = "bld-yas-101",
            buildingName = "برج یاس",
            token = "PM-YAS-ABCDEF",
            generatedAt = System.currentTimeMillis(),
            expiresAt = System.currentTimeMillis() + StoreAndForwardRelay.ONE_DAY_MILLIS
        )
        val outFile = QrShareHelper.writeQrCardToCacheFile(
            context = context,
            buildingId = "bld-yas-101",
            qrContent = link,
            buildingName = "برج یاس",
            inviteCode = "PARMIS-YAS-ABCDEF"
        )
        assertNotNull(outFile)
        assertTrue(outFile!!.exists())
        assertTrue(outFile.length() > 100L)
    }
}
