package com.example.data.sync

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn

object FirestoreRealtimeObserversHelper {

    fun <T> observeSubcollection(
        firestoreProvider: () -> FirebaseFirestore?,
        authProvider: () -> String?,
        buildingId: String,
        subcollection: String,
        ioDispatcher: CoroutineDispatcher,
        onError: ((String) -> Unit)? = null,
        mapper: (DocumentSnapshot) -> T?
    ): Flow<List<T>> = callbackFlow {
        val firestore = firestoreProvider()
        val uid = authProvider()
        if (firestore == null || uid.isNullOrBlank() || buildingId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val registration = firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
            .document(buildingId)
            .collection(subcollection)
            .whereArrayContains("memberUids", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    val msg = "${error.code}: ${error.message.orEmpty()}"
                    android.util.Log.w("RealtimeObserver", "$subcollection listener error for $buildingId: $msg")
                    onError?.invoke(msg)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    trySend(snapshot.documents.mapNotNull(mapper))
                }
            }
        awaitClose { registration.remove() }
    }.flowOn(ioDispatcher)

    fun observeJoinRequests(
        firestoreProvider: () -> FirebaseFirestore?,
        authProvider: () -> String?,
        buildingId: String,
        ioDispatcher: CoroutineDispatcher
    ): Flow<List<CloudJoinRequestItem>> = callbackFlow {
        val firestore = firestoreProvider()
        val uid = authProvider()
        if (firestore == null || uid.isNullOrBlank() || buildingId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val registration = firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
            .document(buildingId)
            .collection(CloudJoinRequestHelper.SUBCOLLECTION_JOIN_REQUESTS)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    android.util.Log.w(
                        "RealtimeObserver",
                        "join_requests listener error for $buildingId: ${error.code} ${error.message}"
                    )
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val items = snapshot.documents.mapNotNull {
                        CloudJoinRequestHelper.mapDocToJoinRequestItem(it, buildingId)
                    }
                    trySend(items)
                }
            }
        awaitClose { registration.remove() }
    }.flowOn(ioDispatcher)

    const val MAX_LIVE_LOCATION_LISTENERS = 25

    /**
     * شنود زنده و محدود (حداکثر ۲۵ تکنسین فعال/اعزام‌شده) برای اسناد موقعیت مکانی جداشده
     * در مسیر buildings/{buildingId}/technicians/{techId}/live/location
     */
    fun observeLiveTechnicianLocations(
        firestoreProvider: () -> FirebaseFirestore?,
        authProvider: () -> String?,
        buildingId: String,
        technicianIds: List<String>,
        ioDispatcher: CoroutineDispatcher
    ): Flow<List<com.example.data.model.TechnicianLiveLocationEntity>> = callbackFlow {
        val firestore = firestoreProvider()
        val uid = authProvider()
        val boundedIds = technicianIds
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(MAX_LIVE_LOCATION_LISTENERS)
        if (firestore == null || uid.isNullOrBlank() || buildingId.isBlank() || boundedIds.isEmpty()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val latestById = java.util.concurrent.ConcurrentHashMap<String, com.example.data.model.TechnicianLiveLocationEntity>()
        val registrations = boundedIds.map { techId ->
            firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(DefaultRoomFirestoreSyncService.SUBCOLLECTION_TECHNICIANS)
                .document(techId)
                .collection("live")
                .document("location")
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        android.util.Log.w(
                            "RealtimeObserver",
                            "live location listener error for $techId: ${error.code} ${error.message}"
                        )
                        return@addSnapshotListener
                    }
                    if (snapshot != null && snapshot.exists()) {
                        RepairFirestoreSyncMappers.mapDocToLiveLocation(techId, buildingId, snapshot)?.let { loc ->
                            latestById[techId] = loc
                            trySend(latestById.values.toList())
                        }
                    }
                }
        }
        awaitClose { registrations.forEach { it.remove() } }
    }.flowOn(ioDispatcher)
}
