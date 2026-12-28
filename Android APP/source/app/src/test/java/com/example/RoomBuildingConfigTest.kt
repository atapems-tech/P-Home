package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.dao.BuildingDao
import com.example.data.database.AppDatabase
import com.example.data.model.BuildingConfigEntity
import com.example.data.sync.StoreAndForwardRelay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class RoomBuildingConfigTest {

    private lateinit var database: AppDatabase
    private lateinit var dao: BuildingDao
    private lateinit var relay: StoreAndForwardRelay

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.buildingDao()
        relay = StoreAndForwardRelay()
    }

    @After
    fun closeDb() {
        database.close()
    }

    @Test
    fun testInsertAndRetrieveBuildingConfiguration() = runBlocking {
        val now = System.currentTimeMillis()
        val expiresAt = now + StoreAndForwardRelay.ONE_DAY_MILLIS
        val token = "NILUFAR-SECURE-99"

        val initialConfig = BuildingConfigEntity(
            id = "primary_building",
            buildingName = "مجتمع مسکونی نیلوفر",
            address = "تهران، خیابان شریعتی، پلاک ۱۴",
            totalFloors = 5,
            totalUnits = 10,
            totalAreaSqm = 950.0,
            managerName = "مهندس صابر احمدی",
            managerPhone = "09123456789",
            rules = "رعایت سکوت شبانه و پرداخت به موقع شارژ",
            chargeCalculationType = "COMPOSITE",
            baseCharge = 500000L,
            ratePerSqm = 6000L,
            ratePerPerson = 90000L,
            billingCycle = "ماهانه",
            relaySyncToken = token,
            activeQrPayload = relay.generateInvitationQr("bld-nilufar-001", "مجتمع مسکونی نیلوفر", token),
            qrGeneratedAt = now,
            qrExpiresAt = expiresAt,
            qrRelayToken = token,
            qrDescription = "کد QR دعوت معتبر ۲۴ ساعته",
            isManagerOnline = true,
            lastSyncTimestamp = now,
            updatedAt = now
        )

        dao.insertOrUpdateBuildingConfig(initialConfig)

        val retrieved = dao.getBuildingConfig("primary_building")
        assertNotNull(retrieved)
        assertEquals("مجتمع مسکونی نیلوفر", retrieved!!.buildingName)
        assertEquals("تهران، خیابان شریعتی، پلاک ۱۴", retrieved.address)
        assertEquals(5, retrieved.totalFloors)
        assertEquals(10, retrieved.totalUnits)
        assertEquals(950.0, retrieved.totalAreaSqm, 0.001)
        assertEquals("مهندس صابر احمدی", retrieved.managerName)
        assertEquals("09123456789", retrieved.managerPhone)
        assertEquals("COMPOSITE", retrieved.chargeCalculationType)
        assertEquals(500000L, retrieved.baseCharge)
        assertEquals(6000L, retrieved.ratePerSqm)
        assertEquals(90000L, retrieved.ratePerPerson)
        assertEquals(token, retrieved.relaySyncToken)
        assertEquals(token, retrieved.qrRelayToken)
        assertTrue(retrieved.isQrActive(now + 1000L))
        assertTrue(retrieved.qrRemainingMillis(now) > 0)
    }

    @Test
    fun testActiveQrCodeMetadataUpdateAndSessionPersistence() = runBlocking {
        val initialConfig = BuildingConfigEntity.createDefault(
            relay = relay,
            domainBuildingId = "bld-test-001",
            buildingName = "مجتمع مسکونی نیلوفر"
        )
        dao.insertOrUpdateBuildingConfig(initialConfig)

        val retrieved1 = dao.getBuildingConfig()
        assertNotNull(retrieved1)
        assertNotNull(retrieved1!!.activeQrPayload)

        // Manager regenerates a new 24-hour QR code
        val newGeneratedAt = System.currentTimeMillis()
        val newExpiresAt = newGeneratedAt + StoreAndForwardRelay.ONE_DAY_MILLIS
        val newToken = "REGENERATED-TOKEN-77"
        val newPayload = relay.generateInvitationQr(
            buildingId = "bld-nilufar-001",
            buildingName = "مجتمع مسکونی نیلوفر",
            token = newToken
        )

        dao.updateActiveQrMetadata(
            id = "primary_building",
            payload = newPayload,
            generatedAt = newGeneratedAt,
            expiresAt = newExpiresAt,
            token = newToken,
            updatedAt = newGeneratedAt
        )

        // Verify that the updated QR metadata is accurately persisted in Room
        val retrieved2 = dao.getBuildingConfig()
        assertNotNull(retrieved2)
        assertEquals(newPayload, retrieved2!!.activeQrPayload)
        assertEquals(newGeneratedAt, retrieved2.qrGeneratedAt)
        assertEquals(newExpiresAt, retrieved2.qrExpiresAt)
        assertEquals(newToken, retrieved2.qrRelayToken)
        assertTrue(retrieved2.isQrActive(newGeneratedAt + 3600000L))
    }

    @Test
    fun testReactiveFlowEmissionOnConfigAndQrUpdates() = runBlocking {
        val initialConfig = BuildingConfigEntity.createDefault(
            relay = relay,
            domainBuildingId = "bld-test-001",
            buildingName = "مجتمع مسکونی نیلوفر"
        )
        dao.insertOrUpdateBuildingConfig(initialConfig)

        // Observe through Flow
        val flowValue1 = dao.getPrimaryBuildingConfigFlow().first()
        assertNotNull(flowValue1)
        assertEquals("مجتمع مسکونی نیلوفر", flowValue1!!.buildingName)

        // Update building specs (e.g. manager changes calculation formula and units)
        val updatedConfig = flowValue1.copy(
            buildingName = "مجتمع مسکونی نیلوفر شرقی",
            totalUnits = 16,
            chargeCalculationType = "BY_AREA",
            ratePerSqm = 8500L
        )
        dao.insertOrUpdateBuildingConfig(updatedConfig)

        val flowValue2 = dao.getPrimaryBuildingConfigFlow().first()
        assertNotNull(flowValue2)
        assertEquals("مجتمع مسکونی نیلوفر شرقی", flowValue2!!.buildingName)
        assertEquals(16, flowValue2.totalUnits)
        assertEquals("BY_AREA", flowValue2.chargeCalculationType)
        assertEquals(8500L, flowValue2.ratePerSqm)
    }

    @Test
    fun testQrExpirationLogic() {
        val now = System.currentTimeMillis()
        val expiredTimestamp = now - 1000L

        val configWithExpiredQr = BuildingConfigEntity(
            id = "test_expired",
            buildingName = "تست",
            address = "آدرس",
            activeQrPayload = "BUILDING_INVITE|bld-1|تست|TOKEN|100|$expiredTimestamp",
            qrGeneratedAt = now - 90000000L,
            qrExpiresAt = expiredTimestamp,
            qrRelayToken = "TOKEN"
        )

        assertFalse(configWithExpiredQr.isQrActive(now))
        assertEquals(0L, configWithExpiredQr.qrRemainingMillis(now))

        val activeTimestamp = now + 3600000L
        val configWithActiveQr = configWithExpiredQr.copy(
            qrExpiresAt = activeTimestamp
        )
        assertTrue(configWithActiveQr.isQrActive(now))
        assertTrue(configWithActiveQr.qrRemainingMillis(now) > 0L)
    }

    @Test
    fun testConversionToBuildingEntityAndChargeRule() {
        val config = BuildingConfigEntity(
            id = "primary_building",
            buildingName = "برج بهار",
            address = "تهران، اقدسیه",
            totalFloors = 10,
            totalUnits = 20,
            totalAreaSqm = 2400.0,
            managerName = "احمدی",
            managerPhone = "09120000000",
            chargeCalculationType = "BY_PERSON_COUNT",
            baseCharge = 200000L,
            ratePerPerson = 150000L,
            billingCycle = "فصلی",
            activeQrPayload = "QR_PAYLOAD",
            qrGeneratedAt = 1000L,
            qrExpiresAt = 2000L,
            qrRelayToken = "RELAY_TOKEN"
        )

        val buildingEntity = config.toBuildingEntity()
        assertEquals("برج بهار", buildingEntity.name)
        assertEquals("تهران، اقدسیه", buildingEntity.address)
        assertEquals(10, buildingEntity.totalFloors)
        assertEquals(20, buildingEntity.totalUnits)
        assertEquals("QR_PAYLOAD", buildingEntity.activeQrPayload)
        assertEquals(1000L, buildingEntity.qrGeneratedAt)
        assertEquals(2000L, buildingEntity.qrExpiresAt)
        assertEquals("RELAY_TOKEN", buildingEntity.qrRelayToken)

        val chargeRule = config.toChargeRuleEntity()
        assertEquals("BY_PERSON_COUNT", chargeRule.calculationFormula)
        assertEquals(150000L, chargeRule.ratePerPerson)
        assertEquals("فصلی", chargeRule.billingCycle)
    }

    @Test
    fun testDefaultBuildingConfigStartsCleanWithoutDemoData() {
        val blankConfig = BuildingConfigEntity()
        assertEquals("", blankConfig.domainBuildingId)
        assertEquals("", blankConfig.buildingName)
        assertEquals("", blankConfig.address)
        assertEquals(0, blankConfig.totalUnits)
        assertEquals(0L, blankConfig.baseCharge)
        assertEquals(0L, blankConfig.ratePerSqm)
        assertEquals(null, blankConfig.activeQrPayload)

        val cleanCreated = BuildingConfigEntity.createDefault(relay)
        assertEquals("", cleanCreated.buildingName)
        assertEquals(0, cleanCreated.totalUnits)
        assertEquals(null, cleanCreated.activeQrPayload)
    }
}
