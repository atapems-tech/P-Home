package com.example.data.sync

import android.content.Context
import android.util.Log
import com.example.data.repository.AnnouncementExtras
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions

/**
 * همگام‌سازی ابری متاداده تکمیلی اطلاعیه‌ها (پین، انقضا، مخاطبان، پیوست و رسید مطالعه واحدها)
 * روی سند موجود settings/announcement_extras بدون نیاز به تغییر قوانین Firestore.
 */
object AnnouncementExtrasCloudSync {

    private const val TAG = "AnnExtrasCloudSync"
    const val DOC_ANNOUNCEMENT_EXTRAS = "announcement_extras"

    private fun extrasDocRef(context: Context, buildingId: String) =
        CommunityAndFinanceCloudSync.resolveFirestore(context)
            ?.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
            ?.document(buildingId)
            ?.collection(CommunityAndFinanceCloudSync.SUBCOLLECTION_SETTINGS)
            ?.document(DOC_ANNOUNCEMENT_EXTRAS)

    fun pushExtras(context: Context, buildingId: String, extras: AnnouncementExtras) {
        if (buildingId.isBlank() || extras.announcementId.isBlank()) return
        val updatedAt = if (extras.updatedAt > 0L) extras.updatedAt else System.currentTimeMillis()
        val payload = hashMapOf<String, Any?>(
            "announcementId" to extras.announcementId,
            "categoryCode" to extras.categoryCode,
            "isPinned" to extras.isPinned,
            "expiresAtJalali" to extras.expiresAtJalali,
            "eventDateJalali" to extras.eventDateJalali,
            "timeRangeSlot" to extras.timeRangeSlot,
            "audienceType" to extras.audienceType,
            "targetFloors" to extras.targetFloors,
            "attachmentImageUri" to extras.attachmentImageUri,
            "externalLink" to extras.externalLink,
            "readByUnitIds" to extras.readByUnitIds,
            "updatedAt" to updatedAt
        )
        OfflineSyncQueueStore.pushOrEnqueue(
            context = context,
            firestore = CommunityAndFinanceCloudSync.resolveFirestore(context),
            buildingId = buildingId,
            domain = "اطلاعیه‌ها",
            relativeDocPath = "${CommunityAndFinanceCloudSync.SUBCOLLECTION_SETTINGS}/$DOC_ANNOUNCEMENT_EXTRAS",
            payload = hashMapOf("items" to hashMapOf(extras.announcementId to payload)),
            clientUpdatedAt = updatedAt
        )
    }

    fun pushReadReceipt(
        context: Context,
        buildingId: String,
        announcementId: String,
        unitId: String,
        timestamp: Long = System.currentTimeMillis()
    ) {
        if (buildingId.isBlank() || announcementId.isBlank() || unitId.isBlank()) return
        val nested = hashMapOf<String, Any?>(
            "items" to hashMapOf(
                announcementId to hashMapOf(
                    "announcementId" to announcementId,
                    "readByUnitIds" to hashMapOf(unitId to timestamp)
                )
            )
        )
        OfflineSyncQueueStore.pushOrEnqueue(
            context = context,
            firestore = CommunityAndFinanceCloudSync.resolveFirestore(context),
            buildingId = buildingId,
            domain = "رسید مطالعه",
            relativeDocPath = "${CommunityAndFinanceCloudSync.SUBCOLLECTION_SETTINGS}/$DOC_ANNOUNCEMENT_EXTRAS",
            payload = nested,
            clientUpdatedAt = timestamp
        )
    }

    fun deleteExtras(context: Context, buildingId: String, announcementId: String) {
        if (buildingId.isBlank() || announcementId.isBlank()) return
        val docRef = extrasDocRef(context, buildingId) ?: return
        runCatching {
            docRef.update("items.$announcementId", FieldValue.delete())
                .addOnFailureListener { Log.w(TAG, "deleteExtras failed: ${it.message}") }
        }
    }

    fun observeExtras(
        context: Context,
        buildingId: String,
        onRemote: (Map<String, AnnouncementExtras>) -> Unit
    ): ListenerRegistration? {
        if (buildingId.isBlank()) return null
        val docRef = extrasDocRef(context, buildingId) ?: return null
        return runCatching {
            docRef.addSnapshotListener { snap, err ->
                if (err != null || snap == null || !snap.exists()) return@addSnapshotListener
                onRemote(mapSnapshotToExtras(snap))
            }
        }.getOrNull()
    }

    @Suppress("UNCHECKED_CAST")
    private fun mapSnapshotToExtras(snap: DocumentSnapshot): Map<String, AnnouncementExtras> {
        val rawItems = snap.get("items") as? Map<*, *> ?: return emptyMap()
        val result = mutableMapOf<String, AnnouncementExtras>()
        rawItems.forEach { (key, value) ->
            val id = key as? String ?: return@forEach
            val map = value as? Map<*, *> ?: return@forEach
            val floors = (map["targetFloors"] as? List<*>)?.mapNotNull { (it as? Number)?.toInt() } ?: emptyList()
            val reads = mutableMapOf<String, Long>()
            (map["readByUnitIds"] as? Map<*, *>)?.forEach { (uk, uv) ->
                val uId = uk as? String ?: return@forEach
                val ts = (uv as? Number)?.toLong() ?: 0L
                reads[uId] = ts
            }
            result[id] = AnnouncementExtras(
                announcementId = (map["announcementId"] as? String).orEmpty().ifBlank { id },
                categoryCode = (map["categoryCode"] as? String).orEmpty().ifBlank { "GENERAL_NEWS" },
                isPinned = (map["isPinned"] as? Boolean) ?: false,
                expiresAtJalali = (map["expiresAtJalali"] as? String).orEmpty(),
                eventDateJalali = (map["eventDateJalali"] as? String).orEmpty(),
                timeRangeSlot = (map["timeRangeSlot"] as? String).orEmpty(),
                audienceType = (map["audienceType"] as? String).orEmpty().ifBlank { "ALL" },
                targetFloors = floors,
                attachmentImageUri = (map["attachmentImageUri"] as? String).orEmpty(),
                externalLink = (map["externalLink"] as? String).orEmpty(),
                readByUnitIds = reads,
                updatedAt = (map["updatedAt"] as? Number)?.toLong() ?: 0L
            )
        }
        return result
    }
}
