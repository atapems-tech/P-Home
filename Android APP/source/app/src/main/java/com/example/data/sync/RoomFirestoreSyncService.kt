package com.example.data.sync

import android.content.Context
import com.example.data.model.AnnouncementEntity
import com.example.data.model.BuildingEntity
import com.example.data.model.ExpenseEntity
import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.ServiceOfferEntity
import com.example.data.model.TechnicianEntity
import com.example.data.model.UnitEntity
import com.example.data.model.VisitorLogEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * خلاصه نتایج همگام‌سازی کامل بین پایگاه داده محلی Room و Firebase Firestore
 */
data class FirestoreSyncSummary(
    val success: Boolean = true,
    val buildingId: String,
    val timestamp: Long = System.currentTimeMillis(),
    val residentsUploaded: Int = 0,
    val residentsDownloaded: Int = 0,
    val visitorLogsUploaded: Int = 0,
    val visitorLogsDownloaded: Int = 0,
    val unitsSynced: Int = 0,
    val expensesUploaded: Int = 0,
    val paymentsUploaded: Int = 0,
    val ticketsSynced: Int = 0,
    val announcementsSynced: Int = 0,
    val repairOrdersSynced: Int = 0,
    val techniciansSynced: Int = 0,
    val managersSynced: Int = 0,
    val chargeRulesSynced: Int = 0,
    val financialPeriodsSynced: Int = 0,
    val technicianNotificationsSynced: Int = 0,
    val scheduledServicesSynced: Int = 0,
    val serviceOffersSynced: Int = 0,
    val message: String? = null,
    val syncDurationMs: Long = 0L,
    val errors: List<String> = emptyList(),
    val detailedErrors: List<ParsedSyncErrorDetail> = emptyList(),
    val uploadedCount: Int = residentsUploaded + visitorLogsUploaded + expensesUploaded + paymentsUploaded,
    val downloadedCount: Int = residentsDownloaded + visitorLogsDownloaded
)

/**
 * اینترفیس همگام‌سازی داده‌های مدیریت ساختمان بین پایگاه محلی Room و سرویس ابری Firebase Firestore
 * وظیفه:
 * ۱. نگاشت موجودیت‌های Room (ساکنان، لاگ مراجعان، واحدها، امور مالی، تیکت‌ها) به ساختار اسناد Firestore.
 * ۲. دریافت تغییرات ابری Firestore و به‌روزرسانی کش محلی Room برای تضمین استراتژی عملکرد آفلاین (Offline-First).
 * ۳. ارسال رکوردهای ایجاد یا اصلاح‌شده آفلاین به Firestore به محض در دسترس قرار گرفتن اتصال.
 * ۴. پشتیبانی از پایش بی‌درنگ (Realtime Snapshot Listeners) برای به‌روزرسانی فوری داده‌ها در سراسر کلاینت‌ها.
 */
interface RoomFirestoreSyncService {

    /**
     * همگام‌سازی جامع دوطرفه تمام داده‌های مدیریت ساختمان با Firestore
     */
    suspend fun performFullSync(buildingId: String): FirestoreSyncSummary

    /**
     * همگام‌سازی مشخصات کش ساکنان با کالکشن residents در Firestore
     * @return Pair شامل تعداد رکوردهای ارسالی (Upload) و تعداد رکوردهای دریافتی (Download)
     */
    suspend fun syncResidents(buildingId: String): Pair<Int, Int>

    /**
     * ارسال لاگ‌های تردد مراجعان همگام‌نشده محلی و دریافت آخرین ترددهای ثبت‌شده در Firestore
     */
    suspend fun syncVisitorLogs(buildingId: String): Pair<Int, Int>

    /**
     * همگام‌سازی واحدهای مسکونی و وضعیت عضویت ساکنان
     */
    suspend fun syncUnits(buildingId: String): Int

    /**
     * همگام‌سازی فیش‌های واریزی شارژ و ثبت پرداخت‌ها
     */
    suspend fun syncPayments(buildingId: String): Int

    /**
     * همگام‌سازی هزینه‌های جاری ثبت‌شده توسط مدیر در Firestore
     */
    suspend fun syncExpenses(buildingId: String): Int

    /**
     * همگام‌سازی تیکت‌های گزارش خرابی و پاسخ‌های ثبت‌شده
     */
    suspend fun syncTickets(buildingId: String): Int

    /**
     * همگام‌سازی اطلاعیه‌ها و اعلانات مدیر با کالکشن announcements
     */
    suspend fun syncAnnouncements(buildingId: String): Int

    /**
     * همگام‌سازی سفارش‌های تعمیر و دستور کارهای نگهداری با کالکشن repair_orders
     */
    suspend fun syncRepairOrders(buildingId: String): Int = 0

    /**
     * همگام‌سازی شبکه تعمیرکاران و تخصص‌های ثبت‌شده با کالکشن technicians
     */
    suspend fun syncTechnicians(buildingId: String): Int = 0

    suspend fun syncManagers(buildingId: String): Int = 0

    suspend fun syncChargeRules(buildingId: String): Int = 0

    suspend fun syncFinancialPeriods(buildingId: String): Int = 0

    suspend fun syncTechnicianNotifications(buildingId: String): Int = 0

    suspend fun syncScheduledServices(buildingId: String): Int = 0

    suspend fun syncServiceOffers(buildingId: String): Int = 0

    suspend fun pushLiveTechnicianLocation(buildingId: String, technician: TechnicianEntity) {}

    suspend fun pushServiceOffer(buildingId: String, offer: ServiceOfferEntity) {}

    /**
     * همگام‌سازی مشخصات عمومی مجتمع و قوانین ساختمان
     */
    suspend fun syncBuildingInfo(buildingId: String): Boolean

    /**
     * پایش زنده و لحظه‌ای تغییرات ساکنان مجتمع از Firestore
     */
    fun observeFirestoreResidents(buildingId: String): Flow<List<ResidentInfoEntity>>

    /**
     * پایش زنده و لحظه‌ای ترددهای ورودی و خروجی ساختمان از Firestore
     */
    fun observeFirestoreVisitorLogs(buildingId: String): Flow<List<VisitorLogEntity>>

    fun observeFirestoreTechnicians(buildingId: String): Flow<List<TechnicianEntity>> = emptyFlow()

    fun observeFirestoreLiveLocations(
        buildingId: String,
        technicianIds: List<String>
    ): Flow<List<com.example.data.model.TechnicianLiveLocationEntity>> = emptyFlow()

    fun observeFirestoreServiceOffers(buildingId: String): Flow<List<ServiceOfferEntity>> = emptyFlow()

    suspend fun discoverUserBuildingFromCloud(): DiscoveredBuildingResult? = null

    suspend fun lookupCloudInviteCode(code: String): CloudInviteResolutionResult =
        CloudInviteResolutionResult(found = false, errorMessage = "سرویس ابری آماده نیست.")

    suspend fun publishBuildingInviteToCloud(
        building: BuildingEntity,
        qrPayload: String,
        expiresAt: Long,
        relayToken: String
    ) {}

    suspend fun submitCloudJoinRequest(
        buildingId: String,
        inviteToken: String,
        residentName: String,
        residentPhone: String,
        unitNumber: Int,
        requestedRole: String = "RESIDENT"
    ): Result<Unit> = Result.failure(IllegalStateException("CLOUD_UNAVAILABLE"))

    suspend fun syncPendingJoinRequests(buildingId: String): Int = 0

    fun observeFirestoreJoinRequests(buildingId: String): Flow<List<CloudJoinRequestItem>> = emptyFlow()

    suspend fun applyRemoteJoinRequests(buildingId: String, requests: List<CloudJoinRequestItem>): Int = 0

    suspend fun approveMemberInCloud(buildingId: String, unitId: String, unitNumber: Int) {}

    suspend fun rejectMemberInCloud(buildingId: String, unitId: String, unitNumber: Int) {}

    suspend fun checkJoinRequestApprovalInCloud(buildingId: String): CloudJoinRequestItem? = null

    suspend fun runNetworkDiagnostics(
        context: Context,
        buildingId: String,
        relay: StoreAndForwardRelay,
        existingErrors: List<String> = emptyList()
    ): NetworkDiagnosticReport = NetworkDiagnosticReport(
        overallHealthy = false,
        networkConnected = false,
        internetValidated = false,
        transportLabel = "نامشخص",
        cloudAuthSignedIn = false,
        cloudAccountLabel = null,
        cloudUserId = null,
        firestoreReachable = false,
        firestoreLatencyMs = null,
        buildingCloudAccessible = false,
        membershipAclStatus = "UNCHECKED",
        pendingJoinRequestStatus = null,
        unsyncedLocalRecords = 0,
        localRelayOnline = relay.isManagerOnline.value,
        checks = emptyList(),
        parsedSyncErrors = existingErrors.map { SyncErrorParser.parse(it) }
    )
}
