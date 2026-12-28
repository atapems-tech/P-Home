package com.example.data.sync

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.repository.BuildingPoll
import com.example.data.repository.DirectMessageItem
import com.example.data.repository.PollOptionItem
import com.example.data.security.BuildingFinancePolicy
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions

/**
 * همگام‌سازی زنده و ابری Firestore برای:
 * - تنظیمات بانکی، سررسید و جریمه دیرکرد (buildings/{id}/settings/finance_policy)
 * - نظرسنجی‌ها و آرای واحدها (buildings/{id}/polls/{pollId})
 * - گفتگوی مستقیم مدیر و ساکنان (buildings/{id}/direct_messages/{msgId})
 */
object CommunityAndFinanceCloudSync {

    private const val TAG = "CommunityCloudSync"
    const val SUBCOLLECTION_SETTINGS = "settings"
    const val DOC_FINANCE_POLICY = "finance_policy"
    const val SUBCOLLECTION_POLLS = "polls"
    const val SUBCOLLECTION_DIRECT_MESSAGES = "direct_messages"

    fun resolveFirestore(context: Context): FirebaseFirestore? {
        return try {
            if (FirebaseApp.getApps(context).isEmpty()) return null
            if (FirebaseAuth.getInstance().currentUser == null) return null
            val app = FirebaseApp.getInstance()
            val dbId = app.applicationContext.getString(R.string.firestore_database_id)
            if (dbId.isNotBlank()) FirebaseFirestore.getInstance(app, dbId)
            else FirebaseFirestore.getInstance(app)
        } catch (t: Throwable) {
            Log.w(TAG, "Firestore unavailable: ${t.message}")
            null
        }
    }

    // --- Finance Policy ---
    fun pushFinancePolicy(context: Context, buildingId: String, policy: BuildingFinancePolicy) {
        if (buildingId.isBlank()) return
        val fs = resolveFirestore(context)
        val uid = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull().orEmpty()
        val updatedAt = if (policy.updatedAt > 0L) policy.updatedAt else System.currentTimeMillis()
        val data = hashMapOf<String, Any?>(
            "buildingId" to buildingId,
            "updatedBy" to uid,
            "bankName" to policy.bankName,
            "accountHolderName" to policy.accountHolderName,
            "cardNumber" to policy.cardNumber,
            "iban" to policy.iban,
            "paymentDueDayOfMonth" to policy.paymentDueDayOfMonth,
            "lateFeeEnabled" to policy.lateFeeEnabled,
            "lateFeePercent" to policy.lateFeePercent,
            "lateFeeGraceDays" to policy.lateFeeGraceDays,
            "updatedAt" to updatedAt
        )
        OfflineSyncQueueStore.pushOrEnqueue(
            context = context,
            firestore = fs,
            buildingId = buildingId,
            domain = "تنظیمات مالی",
            relativeDocPath = "$SUBCOLLECTION_SETTINGS/$DOC_FINANCE_POLICY",
            payload = data,
            clientUpdatedAt = updatedAt
        )
    }

    fun observeFinancePolicy(
        context: Context,
        buildingId: String,
        onRemotePolicy: (BuildingFinancePolicy) -> Unit
    ): ListenerRegistration? {
        if (buildingId.isBlank()) return null
        val fs = resolveFirestore(context) ?: return null
        return runCatching {
            fs.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(SUBCOLLECTION_SETTINGS)
                .document(DOC_FINANCE_POLICY)
                .addSnapshotListener { snap, error ->
                    if (error != null || snap == null || !snap.exists()) return@addSnapshotListener
                    mapDocToFinancePolicy(snap)?.let(onRemotePolicy)
                }
        }.getOrNull()
    }

    fun mapDocToFinancePolicy(doc: DocumentSnapshot): BuildingFinancePolicy? {
        return try {
            BuildingFinancePolicy(
                bankName = doc.getString("bankName").orEmpty(),
                accountHolderName = doc.getString("accountHolderName").orEmpty(),
                cardNumber = doc.getString("cardNumber").orEmpty(),
                iban = doc.getString("iban").orEmpty(),
                paymentDueDayOfMonth = (doc.getLong("paymentDueDayOfMonth") ?: 10L).toInt().coerceIn(1, 29),
                lateFeeEnabled = doc.getBoolean("lateFeeEnabled") ?: false,
                lateFeePercent = (doc.getDouble("lateFeePercent") ?: 2.0).coerceIn(0.0, 25.0),
                lateFeeGraceDays = (doc.getLong("lateFeeGraceDays") ?: 3L).toInt().coerceIn(0, 15),
                updatedAt = doc.getLong("updatedAt") ?: 0L
            )
        } catch (_: Throwable) {
            null
        }
    }

    // --- Polls ---
    fun pushPoll(context: Context, buildingId: String, poll: BuildingPoll) {
        if (buildingId.isBlank() || poll.id.isBlank()) return
        val fs = resolveFirestore(context)
        val uid = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull().orEmpty()
        val updatedAt = System.currentTimeMillis()
        val optionMaps = poll.options.map { mapOf("id" to it.id, "text" to it.text) }
        val data = hashMapOf<String, Any?>(
            "id" to poll.id,
            "buildingId" to buildingId,
            "createdBy" to uid,
            "title" to poll.title,
            "description" to poll.description,
            "options" to optionMaps,
            "votesByUnitId" to poll.votesByUnitId,
            "deadlineDate" to poll.deadlineDate,
            "isClosed" to poll.isClosed,
            "createdDate" to poll.createdDate,
            "createdTimestamp" to poll.createdTimestamp,
            "updatedAt" to updatedAt
        )
        OfflineSyncQueueStore.pushOrEnqueue(
            context = context,
            firestore = fs,
            buildingId = buildingId,
            domain = "نظرسنجی‌ها",
            relativeDocPath = "$SUBCOLLECTION_POLLS/${poll.id}",
            payload = data,
            clientUpdatedAt = updatedAt
        )
    }

    fun pushPollVote(context: Context, buildingId: String, pollId: String, unitId: String, optionId: String) {
        if (buildingId.isBlank() || pollId.isBlank() || unitId.isBlank()) return
        val fs = resolveFirestore(context) ?: return
        runCatching {
            fs.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(SUBCOLLECTION_POLLS)
                .document(pollId)
                .update(
                    mapOf(
                        "votesByUnitId.$unitId" to optionId,
                        "updatedAt" to System.currentTimeMillis()
                    )
                )
                .addOnFailureListener { Log.w(TAG, "pushPollVote failed: ${it.message}") }
        }
    }

    fun pushPollClosed(context: Context, buildingId: String, pollId: String, closed: Boolean) {
        if (buildingId.isBlank() || pollId.isBlank()) return
        val fs = resolveFirestore(context) ?: return
        runCatching {
            fs.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(SUBCOLLECTION_POLLS)
                .document(pollId)
                .update(mapOf("isClosed" to closed, "updatedAt" to System.currentTimeMillis()))
                .addOnFailureListener { Log.w(TAG, "pushPollClosed failed: ${it.message}") }
        }
    }

    fun deleteRemotePoll(context: Context, buildingId: String, pollId: String) {
        if (buildingId.isBlank() || pollId.isBlank()) return
        OfflineSyncQueueStore.deleteOrEnqueue(
            context = context,
            firestore = resolveFirestore(context),
            buildingId = buildingId,
            domain = "نظرسنجی‌ها",
            relativeDocPath = "$SUBCOLLECTION_POLLS/$pollId"
        )
    }

    fun observePolls(
        context: Context,
        buildingId: String,
        onRemotePolls: (List<BuildingPoll>) -> Unit
    ): ListenerRegistration? {
        if (buildingId.isBlank()) return null
        val fs = resolveFirestore(context) ?: return null
        return runCatching {
            fs.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(SUBCOLLECTION_POLLS)
                .addSnapshotListener { snap, error ->
                    if (error != null || snap == null) return@addSnapshotListener
                    val list = snap.documents.mapNotNull { mapDocToPoll(buildingId, it) }
                    onRemotePolls(list)
                }
        }.getOrNull()
    }

    fun mapDocToPoll(buildingId: String, doc: DocumentSnapshot): BuildingPoll? {
        return try {
            val title = doc.getString("title").orEmpty()
            if (title.isBlank()) return null
            val rawOptions = doc.get("options") as? List<*> ?: emptyList<Any>()
            val options = rawOptions.mapNotNull { item ->
                val map = item as? Map<*, *> ?: return@mapNotNull null
                val id = map["id"]?.toString().orEmpty()
                val text = map["text"]?.toString().orEmpty()
                if (id.isNotBlank() && text.isNotBlank()) PollOptionItem(id, text) else null
            }
            val rawVotes = doc.get("votesByUnitId") as? Map<*, *> ?: emptyMap<Any, Any>()
            val votes = rawVotes.entries.mapNotNull { (k, v) ->
                val key = k?.toString().orEmpty()
                val value = v?.toString().orEmpty()
                if (key.isNotBlank() && value.isNotBlank()) key to value else null
            }.toMap()
            BuildingPoll(
                id = doc.id,
                buildingId = doc.getString("buildingId") ?: buildingId,
                title = title,
                description = doc.getString("description").orEmpty(),
                options = options,
                votesByUnitId = votes,
                deadlineDate = doc.getString("deadlineDate").orEmpty(),
                isClosed = doc.getBoolean("isClosed") ?: false,
                createdDate = doc.getString("createdDate").orEmpty(),
                createdTimestamp = doc.getLong("createdTimestamp") ?: 0L
            )
        } catch (_: Throwable) {
            null
        }
    }

    // --- Direct Messages ---
    fun pushDirectMessage(context: Context, buildingId: String, message: DirectMessageItem) {
        if (buildingId.isBlank() || message.id.isBlank()) return
        val fs = resolveFirestore(context)
        val uid = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull().orEmpty()
        val updatedAt = if (message.createdTimestamp > 0L) message.createdTimestamp else System.currentTimeMillis()
        val data = hashMapOf<String, Any?>(
            "id" to message.id,
            "buildingId" to buildingId,
            "senderUid" to uid,
            "unitId" to message.unitId,
            "unitNumber" to message.unitNumber,
            "residentName" to message.residentName,
            "senderRole" to message.senderRole,
            "body" to message.body,
            "timestampLabel" to message.timestampLabel,
            "createdTimestamp" to message.createdTimestamp,
            "isReadByManager" to message.isReadByManager,
            "isReadByResident" to message.isReadByResident,
            "updatedAt" to updatedAt
        )
        OfflineSyncQueueStore.pushOrEnqueue(
            context = context,
            firestore = fs,
            buildingId = buildingId,
            domain = "پیام‌های مستقیم",
            relativeDocPath = "$SUBCOLLECTION_DIRECT_MESSAGES/${message.id}",
            payload = data,
            clientUpdatedAt = updatedAt
        )
    }

    fun markRemoteThreadRead(
        context: Context,
        buildingId: String,
        messageIds: List<String>,
        readerRole: String
    ) {
        if (buildingId.isBlank() || messageIds.isEmpty()) return
        val fs = resolveFirestore(context) ?: return
        val field = if (readerRole.equals("MANAGER", true)) "isReadByManager" else "isReadByResident"
        runCatching {
            val batch = fs.batch()
            val col = fs.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(SUBCOLLECTION_DIRECT_MESSAGES)
            messageIds.take(40).forEach { id ->
                batch.update(col.document(id), field, true)
            }
            batch.commit().addOnFailureListener { Log.w(TAG, "markRemoteThreadRead failed: ${it.message}") }
        }
    }

    fun observeDirectMessages(
        context: Context,
        buildingId: String,
        onRemoteMessages: (List<DirectMessageItem>) -> Unit
    ): ListenerRegistration? {
        if (buildingId.isBlank()) return null
        val fs = resolveFirestore(context) ?: return null
        return runCatching {
            fs.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(SUBCOLLECTION_DIRECT_MESSAGES)
                .addSnapshotListener { snap, error ->
                    if (error != null || snap == null) return@addSnapshotListener
                    val list = snap.documents.mapNotNull { mapDocToDirectMessage(buildingId, it) }
                    onRemoteMessages(list)
                }
        }.getOrNull()
    }

    fun mapDocToDirectMessage(buildingId: String, doc: DocumentSnapshot): DirectMessageItem? {
        return try {
            val unitId = doc.getString("unitId").orEmpty()
            val body = doc.getString("body").orEmpty()
            if (unitId.isBlank() || body.isBlank()) return null
            DirectMessageItem(
                id = doc.id,
                buildingId = doc.getString("buildingId") ?: buildingId,
                unitId = unitId,
                unitNumber = (doc.getLong("unitNumber") ?: 1L).toInt(),
                residentName = doc.getString("residentName").orEmpty(),
                senderRole = doc.getString("senderRole") ?: "RESIDENT",
                body = body,
                timestampLabel = doc.getString("timestampLabel").orEmpty(),
                createdTimestamp = doc.getLong("createdTimestamp") ?: 0L,
                isReadByManager = doc.getBoolean("isReadByManager") ?: false,
                isReadByResident = doc.getBoolean("isReadByResident") ?: false
            )
        } catch (_: Throwable) {
            null
        }
    }
}
