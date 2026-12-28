package com.example.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.dao.BuildingDao
import com.example.data.dao.ManagerDao
import com.example.data.dao.RepairOrderDao
import com.example.data.dao.ResidentDao
import com.example.data.dao.ScheduledServiceDao
import com.example.data.dao.ServiceOfferDao
import com.example.data.dao.TechnicianDao
import com.example.data.dao.VisitorLogDao
import com.example.data.database.converters.RoomConverters
import com.example.data.model.AnnouncementEntity
import com.example.data.model.AuditLogEntity
import com.example.data.model.BuildingConfigEntity
import com.example.data.model.BuildingEntity
import com.example.data.model.ChargeRuleEntity
import com.example.data.model.ExpenseEntity
import com.example.data.model.FinancialPeriodEntity
import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.ManagerEntity
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.ScheduledServiceEntity
import com.example.data.model.ServiceOfferEntity
import com.example.data.model.TechnicianEntity
import com.example.data.model.TechnicianLiveLocationEntity
import com.example.data.model.TechnicianNotificationEntity
import com.example.data.model.UnitEntity
import com.example.data.model.VisitorLogEntity
import kotlinx.coroutines.CoroutineScope

@Database(
    entities = [
        BuildingConfigEntity::class,
        BuildingEntity::class,
        UnitEntity::class,
        ChargeRuleEntity::class,
        FinancialPeriodEntity::class,
        ExpenseEntity::class,
        PaymentReceiptEntity::class,
        MaintenanceTicketEntity::class,
        AnnouncementEntity::class,
        AuditLogEntity::class,
        ResidentInfoEntity::class,
        VisitorLogEntity::class,
        RepairOrderEntity::class,
        TechnicianEntity::class,
        TechnicianNotificationEntity::class,
        ManagerEntity::class,
        ScheduledServiceEntity::class,
        ServiceOfferEntity::class,
        TechnicianLiveLocationEntity::class,
        SyncOutboxEntity::class
    ],
    version = 14,
    exportSchema = true
)
@TypeConverters(RoomConverters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun buildingDao(): BuildingDao
    abstract fun residentDao(): ResidentDao
    abstract fun visitorLogDao(): VisitorLogDao
    abstract fun repairOrderDao(): RepairOrderDao
    abstract fun technicianDao(): TechnicianDao
    abstract fun managerDao(): ManagerDao
    abstract fun scheduledServiceDao(): ScheduledServiceDao
    abstract fun serviceOfferDao(): ServiceOfferDao
    abstract fun syncOutboxDao(): SyncOutboxDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val tablesNeedingBoth = listOf(
                    "buildings",
                    "units",
                    "charge_rules",
                    "financial_periods",
                    "expenses",
                    "payment_receipts",
                    "maintenance_tickets",
                    "announcements",
                    "audit_logs",
                    "resident_cache",
                    "visitor_logs",
                    "repair_orders",
                    "technicians",
                    "technician_notifications"
                )
                tablesNeedingBoth.forEach { table ->
                    db.execSQL("ALTER TABLE $table ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                    db.execSQL("ALTER TABLE $table ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC'")
                }
                db.execSQL("ALTER TABLE building_config ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC'")
                db.execSQL("ALTER TABLE managers ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'PENDING_SYNC'")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE maintenance_tickets ADD COLUMN supporterUnitsCsv TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE maintenance_tickets ADD COLUMN supporterCount INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE maintenance_tickets ADD COLUMN createdTimestamp INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `scheduled_services` (
                        `id` TEXT NOT NULL,
                        `buildingId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `serviceCategory` TEXT NOT NULL,
                        `intervalDays` INTEGER NOT NULL,
                        `lastCompletedTimestamp` INTEGER NOT NULL,
                        `nextDueTimestamp` INTEGER NOT NULL,
                        `vendorName` TEXT NOT NULL,
                        `vendorPhone` TEXT NOT NULL,
                        `estimatedBudget` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `activeOrderId` TEXT,
                        `lastCompletedOrderCode` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_scheduled_services_buildingId` ON `scheduled_services` (`buildingId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_scheduled_services_activeOrderId` ON `scheduled_services` (`activeOrderId`)")
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `service_offers` (
                        `id` TEXT NOT NULL,
                        `buildingId` TEXT NOT NULL,
                        `technicianId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `technicianName` TEXT NOT NULL,
                        `technicianPhone` TEXT NOT NULL,
                        `companyName` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `serviceCategory` TEXT NOT NULL,
                        `originalPrice` INTEGER NOT NULL,
                        `discountedPrice` INTEGER NOT NULL,
                        `discountPercent` INTEGER NOT NULL,
                        `promoCode` TEXT NOT NULL,
                        `termsNote` TEXT NOT NULL,
                        `maxRedemptions` INTEGER NOT NULL,
                        `redemptionsCount` INTEGER NOT NULL,
                        `claimedUnitsCsv` TEXT NOT NULL,
                        `expiresAt` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `isFeaturedByManager` INTEGER NOT NULL,
                        `createdTimestamp` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_service_offers_buildingId` ON `service_offers` (`buildingId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_service_offers_technicianId` ON `service_offers` (`technicianId`)")
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `repair_orders` ADD COLUMN `technicianId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_repair_orders_technicianId` ON `repair_orders` (`technicianId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_technicians_isOnline_isVerified` ON `technicians` (`isOnline`, `isVerified`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `technician_live_locations` (
                        `technicianId` TEXT NOT NULL,
                        `buildingId` TEXT NOT NULL,
                        `latitude` REAL,
                        `longitude` REAL,
                        `currentZone` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`technicianId`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_technician_live_locations_buildingId` ON `technician_live_locations` (`buildingId`)")
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `technician_live_locations` (`technicianId`, `buildingId`, `latitude`, `longitude`, `currentZone`, `updatedAt`, `syncStatus`)
                    SELECT `id`, `buildingId`, `latitude`, `longitude`, `currentZone`,
                           CASE WHEN `locationUpdatedAt` > 0 THEN `locationUpdatedAt` ELSE `updatedTimestamp` END,
                           'PENDING_SYNC'
                    FROM `technicians`
                    WHERE `latitude` IS NOT NULL OR `longitude` IS NOT NULL OR `currentZone` != '' OR `locationUpdatedAt` > 0
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    UPDATE `repair_orders`
                    SET `technicianId` = COALESCE(
                        (SELECT t.`id` FROM `technicians` t
                         WHERE t.`phoneNumber` != '' AND t.`phoneNumber` = `repair_orders`.`technicianPhone`
                         LIMIT 1),
                        (SELECT t.`id` FROM `technicians` t
                         WHERE t.`fullName` != '' AND LOWER(TRIM(t.`fullName`)) = LOWER(TRIM(`repair_orders`.`technicianName`))
                         LIMIT 1),
                        ''
                    )
                    WHERE `technicianId` = '' AND (`technicianPhone` != '' OR `technicianName` != '')
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sync_outbox` (
                        `id` TEXT NOT NULL,
                        `buildingId` TEXT NOT NULL,
                        `domain` TEXT NOT NULL,
                        `relativeDocPath` TEXT NOT NULL,
                        `opType` TEXT NOT NULL,
                        `payloadJson` TEXT NOT NULL,
                        `clientUpdatedAt` INTEGER NOT NULL,
                        `retryCount` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getDatabase(context: Context, @Suppress("UNUSED_PARAMETER") scope: CoroutineScope): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "building_manager_master.db"
                )
                    .addMigrations(MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14)
                    .addCallback(object : RoomDatabase.Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                        }
                    })
                    .build()
                INSTANCE = instance
                instance
            }
        }

        suspend fun populateInitialBuildingData(dao: BuildingDao) {
            AppDatabaseSeeder.populateInitialBuildingData(dao)
        }
    }
}
