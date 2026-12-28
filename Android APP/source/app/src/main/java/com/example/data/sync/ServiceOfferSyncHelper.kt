package com.example.data.sync

import com.example.data.dao.BuildingDao
import com.example.data.model.RepairServiceCategory
import com.example.data.model.ServiceOfferEntity
import com.example.data.model.TechnicianEntity
import com.example.data.sync.FirestoreSubcollectionSyncHelper.awaitTask
import com.example.util.OperationType
import com.example.util.handleFirestoreError
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException

/**
 * نگاشت و همگام‌سازی ابری تابلو تخفیف‌های سرویس‌کاران و ارسال فوری موقعیت زنده GPS تعمیرکاران به Firestore
 */
internal object ServiceOfferSyncHelper {

    private fun normalizeMap(map: Map<String, Any?>): Map<String, Any> =
        map.filterValues { it != null }.mapValues { it.value!! }

    private fun safeCategory(raw: String): String =
        if (RepairServiceCategory.OPTIONS.any { it.first == raw }) raw else RepairServiceCategory.GENERAL

    private suspend fun resolveBuildingAcl(
        firestore: FirebaseFirestore,
        buildingId: String,
        uid: String
    ): Triple<String, List<String>, List<String>> {
        return try {
            val snap = firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .get()
                .awaitTask()
            if (!snap.exists()) return Triple(uid, listOf(uid), listOf(uid))
            val ownerId = snap.getString("ownerId")?.takeIf { it.isNotBlank() } ?: uid
            val managers = ((snap.get("managerUids") as? List<*>)?.filterIsInstance<String>().orEmpty() + ownerId).distinct()
            val members = ((snap.get("memberUids") as? List<*>)?.filterIsInstance<String>().orEmpty() + managers + uid).distinct()
            Triple(ownerId, managers, members)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            Triple(uid, listOf(uid), listOf(uid))
        }
    }

    fun mapServiceOfferToCreateMap(
        o: ServiceOfferEntity,
        buildingId: String,
        uid: String,
        ownerId: String = uid,
        managerUids: List<String> = listOf(uid),
        memberUids: List<String> = listOf(uid)
    ): Map<String, Any> = normalizeMap(
        mapOf(
            "buildingId" to buildingId,
            "ownerId" to ownerId,
            "userId" to uid,
            "managerUids" to managerUids,
            "memberUids" to memberUids,
            "technicianId" to o.technicianId.ifBlank { "tech-unknown" },
            "technicianName" to o.technicianName.ifBlank { "سرویس‌کار متخصص" },
            "technicianPhone" to o.technicianPhone,
            "companyName" to o.companyName,
            "title" to o.title.ifBlank { "خدمات تخفیف‌دار" },
            "description" to o.description,
            "serviceCategory" to safeCategory(o.serviceCategory),
            "originalPrice" to o.originalPrice.coerceAtLeast(0L),
            "discountedPrice" to o.discountedPrice.coerceAtLeast(0L),
            "discountPercent" to o.discountPercent.coerceIn(1, 90),
            "promoCode" to o.promoCode,
            "termsNote" to o.termsNote,
            "maxRedemptions" to o.maxRedemptions.coerceIn(1, 500),
            "redemptionsCount" to o.redemptionsCount.coerceIn(0, 500),
            "claimedUnitsCsv" to o.claimedUnitsCsv,
            "expiresAt" to o.expiresAt.coerceAtLeast(0L),
            "isActive" to o.isActive,
            "isFeaturedByManager" to o.isFeaturedByManager,
            "createdTimestamp" to o.createdTimestamp.coerceAtLeast(0L),
            "updatedTimestamp" to o.updatedAt.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapServiceOfferToCreatorUpdateMap(o: ServiceOfferEntity): Map<String, Any> = normalizeMap(
        mapOf(
            "title" to o.title.ifBlank { "خدمات تخفیف‌دار" },
            "description" to o.description,
            "serviceCategory" to safeCategory(o.serviceCategory),
            "originalPrice" to o.originalPrice.coerceAtLeast(0L),
            "discountedPrice" to o.discountedPrice.coerceAtLeast(0L),
            "discountPercent" to o.discountPercent.coerceIn(1, 90),
            "promoCode" to o.promoCode,
            "termsNote" to o.termsNote,
            "maxRedemptions" to o.maxRedemptions.coerceIn(1, 500),
            "expiresAt" to o.expiresAt.coerceAtLeast(0L),
            "isActive" to o.isActive,
            "technicianPhone" to o.technicianPhone,
            "companyName" to o.companyName,
            "updatedTimestamp" to o.updatedAt.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapServiceOfferToManagerUpdateMap(o: ServiceOfferEntity): Map<String, Any> = normalizeMap(
        mapOf(
            "isActive" to o.isActive,
            "isFeaturedByManager" to o.isFeaturedByManager,
            "redemptionsCount" to o.redemptionsCount.coerceIn(0, 500),
            "claimedUnitsCsv" to o.claimedUnitsCsv,
            "updatedTimestamp" to o.updatedAt.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapServiceOfferToClaimUpdateMap(o: ServiceOfferEntity): Map<String, Any> = normalizeMap(
        mapOf(
            "redemptionsCount" to o.redemptionsCount.coerceIn(0, 500),
            "claimedUnitsCsv" to o.claimedUnitsCsv,
            "updatedTimestamp" to o.updatedAt.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapDocToServiceOffer(doc: DocumentSnapshot): ServiceOfferEntity? {
        val data = doc.data ?: return null
        return try {
            ServiceOfferEntity(
                id = doc.id,
                buildingId = data["buildingId"] as? String ?: "",
                technicianId = data["technicianId"] as? String ?: "",
                userId = data["userId"] as? String ?: "",
                technicianName = data["technicianName"] as? String ?: "",
                technicianPhone = data["technicianPhone"] as? String ?: "",
                companyName = data["companyName"] as? String ?: "",
                title = data["title"] as? String ?: "",
                description = data["description"] as? String ?: "",
                serviceCategory = safeCategory(data["serviceCategory"] as? String ?: RepairServiceCategory.GENERAL),
                originalPrice = (data["originalPrice"] as? Number)?.toLong() ?: 0L,
                discountedPrice = (data["discountedPrice"] as? Number)?.toLong() ?: 0L,
                discountPercent = ((data["discountPercent"] as? Number)?.toInt() ?: 15).coerceIn(1, 90),
                promoCode = data["promoCode"] as? String ?: "",
                termsNote = data["termsNote"] as? String ?: "",
                maxRedemptions = ((data["maxRedemptions"] as? Number)?.toInt() ?: 20).coerceIn(1, 500),
                redemptionsCount = ((data["redemptionsCount"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
                claimedUnitsCsv = data["claimedUnitsCsv"] as? String ?: "",
                expiresAt = (data["expiresAt"] as? Number)?.toLong() ?: 0L,
                isActive = data["isActive"] as? Boolean ?: true,
                isFeaturedByManager = data["isFeaturedByManager"] as? Boolean ?: false,
                createdTimestamp = (data["createdTimestamp"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                updatedAt = (data["updatedTimestamp"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                syncStatus = "SYNCED"
            )
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun syncServiceOffers(
        firestore: FirebaseFirestore,
        buildingDao: BuildingDao,
        buildingId: String,
        uid: String,
        canManageBuilding: Boolean,
        errors: MutableList<String>
    ): Int {
        val path = "${DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS}/$buildingId/${DefaultRoomFirestoreSyncService.SUBCOLLECTION_SERVICE_OFFERS}"
        return try {
            val col = firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(DefaultRoomFirestoreSyncService.SUBCOLLECTION_SERVICE_OFFERS)
            val remoteDocs = col.whereArrayContains("memberUids", uid).get().awaitTask().documents
            val remoteOffers = remoteDocs.mapNotNull { mapDocToServiceOffer(it) }
            val remoteOfferById = remoteOffers.associateBy { it.id }
            val remoteRawMap = remoteDocs.associateBy { it.id }

            val localOffers = buildingDao.getAllServiceOffers()
            val localById = localOffers.associateBy { it.id }
            if (localOffers.isNotEmpty()) {
                val (ownerId, managers, members) = resolveBuildingAcl(firestore, buildingId, uid)
                val writeOps = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()
                val syncedLocal = mutableListOf<ServiceOfferEntity>()
                localOffers.forEach { offer ->
                    val docRef = col.document(offer.id)
                    val remoteDoc = remoteRawMap[offer.id]
                    val remoteOffer = remoteOfferById[offer.id]
                    if (remoteDoc != null && remoteOffer != null) {
                        val remoteUserId = remoteDoc.getString("userId").orEmpty()
                        val remoteCount = (remoteDoc.getLong("redemptionsCount") ?: 0L).toInt()
                        val isLocallyModified = offer.syncStatus != "SYNCED" || offer.updatedAt > remoteOffer.updatedAt
                        when {
                            canManageBuilding && isLocallyModified -> {
                                writeOps.add { it.update(docRef, mapServiceOfferToManagerUpdateMap(offer)) }
                                syncedLocal.add(offer.copy(syncStatus = "SYNCED"))
                            }
                            (offer.userId == uid || remoteUserId == uid) && isLocallyModified -> {
                                writeOps.add { it.update(docRef, mapServiceOfferToCreatorUpdateMap(offer)) }
                                syncedLocal.add(offer.copy(syncStatus = "SYNCED"))
                            }
                            offer.redemptionsCount == remoteCount + 1 -> {
                                writeOps.add { it.update(docRef, mapServiceOfferToClaimUpdateMap(offer)) }
                                syncedLocal.add(offer.copy(syncStatus = "SYNCED"))
                            }
                        }
                    } else if (remoteDoc == null) {
                        writeOps.add {
                            it.set(docRef, mapServiceOfferToCreateMap(offer, buildingId, uid, ownerId, managers, members))
                        }
                        syncedLocal.add(offer.copy(syncStatus = "SYNCED"))
                    }
                }
                if (writeOps.isNotEmpty()) {
                    FirestoreSubcollectionSyncHelper.commitBatchedWrites(firestore, writeOps)
                    buildingDao.insertServiceOffers(syncedLocal)
                }
            }

            val remoteToApply = remoteOffers.filter { remote ->
                val local = localById[remote.id]
                local == null || (local.syncStatus == "SYNCED" && remote.updatedAt > local.updatedAt)
            }
            if (remoteToApply.isNotEmpty()) {
                buildingDao.insertServiceOffers(remoteToApply.map { it.copy(syncStatus = "SYNCED") })
            }
            maxOf(remoteOffers.size, localOffers.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errors.add(handleFirestoreError(e, OperationType.WRITE, path))
            0
        } catch (t: Throwable) {
            errors.add("خطا در $path: ${t.localizedMessage ?: "نامشخص"}")
            0
        }
    }

    suspend fun pushLiveTechnicianLocation(
        firestore: FirebaseFirestore,
        buildingId: String,
        uid: String,
        technician: TechnicianEntity
    ) {
        if (buildingId.isBlank() || technician.id.isBlank()) return
        val path = "${DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS}/$buildingId/${DefaultRoomFirestoreSyncService.SUBCOLLECTION_TECHNICIANS}/${technician.id}/live/location"
        try {
            val liveRef = firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(DefaultRoomFirestoreSyncService.SUBCOLLECTION_TECHNICIANS)
                .document(technician.id)
                .collection("live")
                .document("location")
            val liveEntity = com.example.data.model.TechnicianLiveLocationEntity(
                technicianId = technician.id,
                buildingId = buildingId,
                latitude = technician.latitude,
                longitude = technician.longitude,
                currentZone = technician.currentZone,
                updatedAt = technician.locationUpdatedAt.takeIf { it > 0L } ?: System.currentTimeMillis(),
                syncStatus = "SYNCED"
            )
            liveRef.set(RepairFirestoreSyncMappers.mapLiveLocationToMap(liveEntity, buildingId, uid)).awaitTask()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w("ServiceOfferSync", handleFirestoreError(e, OperationType.WRITE, path))
        } catch (t: Throwable) {
            android.util.Log.w("ServiceOfferSync", "Failed to push live technician location: ${t.message}")
        }
    }

    suspend fun pushServiceOffer(
        firestore: FirebaseFirestore,
        buildingId: String,
        uid: String,
        offer: ServiceOfferEntity
    ) {
        if (buildingId.isBlank()) return
        val path = "${DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS}/$buildingId/${DefaultRoomFirestoreSyncService.SUBCOLLECTION_SERVICE_OFFERS}/${offer.id}"
        try {
            val docRef = firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(DefaultRoomFirestoreSyncService.SUBCOLLECTION_SERVICE_OFFERS)
                .document(offer.id)
            val snap = docRef.get().awaitTask()
            if (snap.exists()) {
                val remoteUserId = snap.getString("userId").orEmpty()
                val remoteCount = (snap.getLong("redemptionsCount") ?: 0L).toInt()
                when {
                    offer.userId == uid || remoteUserId == uid ->
                        docRef.update(mapServiceOfferToCreatorUpdateMap(offer)).awaitTask()
                    offer.redemptionsCount == remoteCount + 1 ->
                        docRef.update(mapServiceOfferToClaimUpdateMap(offer)).awaitTask()
                    else ->
                        docRef.update(mapServiceOfferToManagerUpdateMap(offer)).awaitTask()
                }
            } else {
                val (ownerId, managers, members) = resolveBuildingAcl(firestore, buildingId, uid)
                docRef.set(mapServiceOfferToCreateMap(offer, buildingId, uid, ownerId, managers, members)).awaitTask()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w("ServiceOfferSync", handleFirestoreError(e, OperationType.WRITE, path))
        } catch (t: Throwable) {
            android.util.Log.w("ServiceOfferSync", "Failed to push service offer: ${t.message}")
        }
    }
}
