package com.example.util

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.util.Log
import com.example.data.model.AnnouncementEntity
import com.example.data.model.UnitEntity
import com.example.data.security.AuthPreferences
import com.example.data.security.BuildingFinancePolicyStore
import com.example.data.sync.CloudJoinRequestHelper
import com.example.data.sync.CommunityAndFinanceCloudSync
import com.example.data.sync.DefaultRoomFirestoreSyncService
import com.example.ui.viewmodel.UserRole
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * سرویس پس‌زمینه دوره‌ای (با JobScheduler بومی اندروید) جهت بررسی:
 * - اطلاعیه‌های فوری جدید برای ساکنان
 * - درخواست‌های عضویت در انتظار تأیید برای مدیر ساختمان
 * - نظرسنجی‌های تازه، پیام‌های مستقیم جدید و یادآوری نزدیک شدن سررسید شارژ ماهانه
 */
class AnnouncementCheckJobService : JobService() {

    private var serviceScope: CoroutineScope? = null
    private var activeJob: Job? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO).also { serviceScope = it }
        activeJob = scope.launch {
            try {
                runCheck(applicationContext)
            } catch (t: Throwable) {
                Log.w(TAG, "Periodic notification check skipped: ${t.message}")
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        activeJob?.cancel()
        serviceScope?.cancel()
        return false
    }

    private fun runCheck(context: Context) {
        if (FirebaseApp.getApps(context).isEmpty()) return
        val auth = FirebaseAuth.getInstance()
        if (auth.currentUser == null) return

        val authPrefs = AuthPreferences(context)
        if (!authPrefs.isLoggedIn()) return

        val buildingId = authPrefs.getActiveBuildingId()
        if (buildingId.isBlank()) return

        val role = authPrefs.getLoggedInRole()
        val firestore = CommunityAndFinanceCloudSync.resolveFirestore(context)
            ?: FirebaseFirestore.getInstance()
        val buildingRef = firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
            .document(buildingId)

        when (role) {
            UserRole.RESIDENT -> {
                if (!AnnouncementNotificationHelper.hasNotificationPermission(context)) return
                val unitId = authPrefs.getLoggedInUnitId()
                checkResidentAnnouncements(context, authPrefs, buildingRef, buildingId)
                checkResidentPolls(context, authPrefs, buildingRef, buildingId)
                checkDirectMessages(context, authPrefs, buildingRef, buildingId, isManager = false, residentUnitId = unitId)
                checkResidentChargeDueReminder(context, authPrefs, buildingRef, buildingId, unitId)
            }
            UserRole.MANAGER -> {
                if (!ManagerNotificationHelper.hasNotificationPermission(context)) return
                checkManagerJoinRequests(context, authPrefs, buildingRef, buildingId)
                checkDirectMessages(context, authPrefs, buildingRef, buildingId, isManager = true, residentUnitId = "")
            }
            UserRole.TECHNICIAN -> Unit
        }
    }

    private fun checkResidentAnnouncements(
        context: Context,
        authPrefs: AuthPreferences,
        buildingRef: com.google.firebase.firestore.DocumentReference,
        buildingId: String
    ) {
        val notifiedKeys = authPrefs.getNotifiedAnnouncementKeys()
        buildingRef.collection(DefaultRoomFirestoreSyncService.SUBCOLLECTION_ANNOUNCEMENTS)
            .get()
            .addOnSuccessListener { snapshot ->
                val buildingName = snapshot.documents.firstOrNull()?.getString("buildingName").orEmpty()
                snapshot.documents.forEach { doc ->
                    val title = doc.getString("title").orEmpty()
                    if (title.isBlank()) return@forEach
                    val entity = AnnouncementEntity(
                        id = doc.id,
                        buildingId = buildingId,
                        title = title,
                        content = doc.getString("content").orEmpty(),
                        priority = doc.getString("priority") ?: "Normal",
                        publishDate = doc.getString("publishDate").orEmpty(),
                        displayRange = doc.getString("displayRange").orEmpty(),
                        targetScope = doc.getString("targetScope") ?: "ALL",
                        createdTimestamp = doc.getLong("createdTimestamp") ?: 0L,
                        updatedAt = doc.getLong("updatedAt") ?: 0L,
                        syncStatus = "SYNCED"
                    )
                    val key = AnnouncementNotificationHelper.buildAnnouncementNotificationKey(entity)
                    if (AnnouncementNotificationHelper.isInstantPushEnabled(entity) && key !in notifiedKeys) {
                        val shown = AnnouncementNotificationHelper.showAnnouncementNotification(
                            context = context,
                            buildingName = buildingName,
                            announcement = entity
                        )
                        if (shown) {
                            authPrefs.markAnnouncementNotified(key)
                        }
                    }
                }
            }
    }

    private fun checkResidentPolls(
        context: Context,
        authPrefs: AuthPreferences,
        buildingRef: com.google.firebase.firestore.DocumentReference,
        buildingId: String
    ) {
        val notifiedPollIds = authPrefs.getNotifiedPollIds()
        buildingRef.collection(CommunityAndFinanceCloudSync.SUBCOLLECTION_POLLS)
            .get()
            .addOnSuccessListener { snapshot ->
                snapshot.documents.forEach { doc ->
                    val poll = CommunityAndFinanceCloudSync.mapDocToPoll(buildingId, doc) ?: return@forEach
                    if (!poll.isClosed && poll.id !in notifiedPollIds) {
                        val shown = CommunityNotificationHelper.showNewPollNotification(
                            context = context,
                            buildingName = "",
                            poll = poll
                        )
                        if (shown) authPrefs.markPollNotified(poll.id)
                    }
                }
            }
    }

    private fun checkDirectMessages(
        context: Context,
        authPrefs: AuthPreferences,
        buildingRef: com.google.firebase.firestore.DocumentReference,
        buildingId: String,
        isManager: Boolean,
        residentUnitId: String
    ) {
        val notifiedMsgIds = authPrefs.getNotifiedDirectMessageIds()
        buildingRef.collection(CommunityAndFinanceCloudSync.SUBCOLLECTION_DIRECT_MESSAGES)
            .get()
            .addOnSuccessListener { snapshot ->
                snapshot.documents.forEach { doc ->
                    val msg = CommunityAndFinanceCloudSync.mapDocToDirectMessage(buildingId, doc) ?: return@forEach
                    val isRelevant = if (isManager) {
                        !msg.senderRole.equals("MANAGER", true) && !msg.isReadByManager
                    } else {
                        msg.senderRole.equals("MANAGER", true) &&
                            !msg.isReadByResident &&
                            (residentUnitId.isBlank() || msg.unitId == residentUnitId)
                    }
                    if (isRelevant && msg.id !in notifiedMsgIds) {
                        val shown = CommunityNotificationHelper.showDirectMessageNotification(
                            context = context,
                            buildingName = "",
                            message = msg
                        )
                        if (shown) authPrefs.markDirectMessageNotified(msg.id)
                    }
                }
            }
    }

    private fun checkResidentChargeDueReminder(
        context: Context,
        authPrefs: AuthPreferences,
        buildingRef: com.google.firebase.firestore.DocumentReference,
        buildingId: String,
        unitId: String
    ) {
        if (unitId.isBlank()) return
        val reminderKey = CommunityNotificationHelper.buildDueReminderKey(unitId)
        if (reminderKey in authPrefs.getNotifiedDueReminderKeys()) return
        val policy = BuildingFinancePolicyStore(context).getPolicy(buildingId)
        val daysRemaining = policy.daysUntilDue()
        if (daysRemaining !in 0..3) return

        buildingRef.collection(DefaultRoomFirestoreSyncService.SUBCOLLECTION_UNITS)
            .document(unitId)
            .get()
            .addOnSuccessListener { doc ->
                if (!doc.exists()) return@addOnSuccessListener
                val debt = doc.getLong("currentDebt") ?: 0L
                if (!CommunityNotificationHelper.shouldTriggerDueReminder(policy, debt)) return@addOnSuccessListener
                val unit = UnitEntity(
                    id = doc.id,
                    buildingId = buildingId,
                    unitNumber = (doc.getLong("unitNumber") ?: 1L).toInt(),
                    residentName = doc.getString("residentName").orEmpty(),
                    residentPhone = doc.getString("residentPhone").orEmpty(),
                    areaSqm = doc.getDouble("areaSqm") ?: 0.0,
                    currentDebt = debt
                )
                val shown = CommunityNotificationHelper.showChargeDueReminderNotification(
                    context = context,
                    buildingName = "",
                    unit = unit,
                    daysRemaining = daysRemaining,
                    policy = policy
                )
                if (shown) authPrefs.markDueReminderNotified(reminderKey)
            }
    }

    private fun checkManagerJoinRequests(
        context: Context,
        authPrefs: AuthPreferences,
        buildingRef: com.google.firebase.firestore.DocumentReference,
        buildingId: String
    ) {
        val notifiedKeys = authPrefs.getNotifiedPendingUnitKeys()
        buildingRef.collection(CloudJoinRequestHelper.SUBCOLLECTION_JOIN_REQUESTS)
            .get()
            .addOnSuccessListener { snapshot ->
                snapshot.documents.forEach { doc ->
                    val status = doc.getString("status").orEmpty()
                    if (!status.equals("PENDING", ignoreCase = true)) return@forEach
                    val unitNumber = (doc.getLong("unitNumber") ?: 0L).toInt()
                    if (unitNumber <= 0) return@forEach
                    val unit = UnitEntity(
                        id = doc.getString("unitId").takeUnless { it.isNullOrBlank() } ?: doc.id,
                        buildingId = buildingId,
                        unitNumber = unitNumber,
                        residentName = doc.getString("residentName").orEmpty(),
                        residentPhone = doc.getString("residentPhone").orEmpty(),
                        areaSqm = 0.0,
                        membershipStatus = "Pending"
                    )
                    val key = ManagerNotificationHelper.buildPendingUnitNotificationKey(unit)
                    if (key !in notifiedKeys) {
                        val shown = ManagerNotificationHelper.showPendingJoinRequestNotification(
                            context = context,
                            buildingName = "",
                            unit = unit
                        )
                        if (shown) {
                            authPrefs.markPendingUnitNotified(key)
                        }
                    }
                }
            }
    }

    companion object {
        private const val TAG = "AnnouncementCheckJob"
        const val JOB_ID = 4107
        const val PERIOD_INTERVAL_MS = 15 * 60_000L

        fun schedulePeriodicCheck(context: Context): Boolean {
            return try {
                val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
                    ?: return false
                val existing = scheduler.allPendingJobs.any { it.id == JOB_ID }
                if (existing) return true

                val component = ComponentName(context, AnnouncementCheckJobService::class.java)
                val jobInfo = JobInfo.Builder(JOB_ID, component)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPeriodic(PERIOD_INTERVAL_MS)
                    .setPersisted(false)
                    .build()

                scheduler.schedule(jobInfo) == JobScheduler.RESULT_SUCCESS
            } catch (t: Throwable) {
                Log.w(TAG, "Unable to schedule periodic check: ${t.message}")
                false
            }
        }
    }
}
