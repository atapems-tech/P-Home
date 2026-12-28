package com.example.data.sync

import android.content.Context
import android.util.Log
import com.example.data.repository.OrderChatMessage
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions

/**
 * همگام‌سازی ابری پیام‌های گفتگوی داخل سفارش تعمیر روی کالکشن:
 * buildings/{buildingId}/order_messages/{messageId}
 */
object OrderChatCloudSync {

    private const val TAG = "OrderChatCloudSync"
    const val SUBCOLLECTION_ORDER_MESSAGES = "order_messages"

    fun pushOrderMessage(
        context: Context,
        buildingId: String,
        message: OrderChatMessage,
        unitId: String = "",
        orderOwnerUid: String = "",
        technicianUid: String = ""
    ) {
        if (buildingId.isBlank() || message.id.isBlank() || message.orderId.isBlank()) return
        val fs = CommunityAndFinanceCloudSync.resolveFirestore(context)
        val uid = runCatching { FirebaseAuth.getInstance().currentUser?.uid.orEmpty() }.getOrDefault("")
        val updatedAt = if (message.timestamp > 0L) message.timestamp else System.currentTimeMillis()
        val data = hashMapOf<String, Any?>(
            "id" to message.id,
            "buildingId" to buildingId,
            "orderId" to message.orderId,
            "unitId" to unitId,
            "orderOwnerUid" to orderOwnerUid,
            "technicianUid" to technicianUid,
            "senderRole" to message.senderRole,
            "senderName" to message.senderName,
            "senderUid" to message.senderUid.ifBlank { uid },
            "body" to message.body,
            "timestamp" to message.timestamp,
            "containsRedactedPhone" to message.containsRedactedPhone,
            "updatedAt" to updatedAt
        )
        OfflineSyncQueueStore.pushOrEnqueue(
            context = context,
            firestore = fs,
            buildingId = buildingId,
            domain = "گفتگوی سفارش",
            relativeDocPath = "$SUBCOLLECTION_ORDER_MESSAGES/${message.id}",
            payload = data,
            clientUpdatedAt = updatedAt
        )
    }

    fun observeOrderMessages(
        context: Context,
        buildingId: String,
        onRemoteMessages: (List<OrderChatMessage>) -> Unit
    ): ListenerRegistration? {
        if (buildingId.isBlank()) return null
        val fs = CommunityAndFinanceCloudSync.resolveFirestore(context) ?: return null
        return runCatching {
            fs.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(SUBCOLLECTION_ORDER_MESSAGES)
                .addSnapshotListener { snap, error ->
                    if (error != null || snap == null) return@addSnapshotListener
                    val mapped = snap.documents.mapNotNull(::mapDocToMessage)
                    if (mapped.isNotEmpty()) {
                        onRemoteMessages(mapped)
                    }
                }
        }.getOrNull()
    }

    private fun mapDocToMessage(doc: DocumentSnapshot): OrderChatMessage? = runCatching {
        val id = doc.getString("id").orEmpty().ifBlank { doc.id }
        val orderId = doc.getString("orderId").orEmpty()
        if (id.isBlank() || orderId.isBlank()) return null
        OrderChatMessage(
            id = id,
            buildingId = doc.getString("buildingId").orEmpty(),
            orderId = orderId,
            senderRole = doc.getString("senderRole").orEmpty().ifBlank { "RESIDENT" },
            senderName = doc.getString("senderName").orEmpty(),
            senderUid = doc.getString("senderUid").orEmpty(),
            body = doc.getString("body").orEmpty(),
            timestamp = doc.getLong("timestamp") ?: 0L,
            containsRedactedPhone = doc.getBoolean("containsRedactedPhone") ?: false
        )
    }.getOrNull()
}
