package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.FirestoreBuilding
import com.example.data.model.FirestoreBuildingUnit
import com.example.data.model.ManagerProfile
import com.example.data.model.ManagerRecord
import com.example.data.model.ResidentProfile
import com.example.data.model.ResidentRecord
import com.example.util.OperationType
import com.example.util.handleFirestoreError
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * مخزن جامع پایگاه داده ابری Firebase Firestore برای ساختارها و داده‌های مدیریت ساختمان
 * مطابق با قوانین امنیتی Zero-Trust و شناسه پایگاه داده اختصاصی.
 */
class FirestoreBuildingRepository(
    private val firestore: FirebaseFirestore,
    private val authProvider: () -> String? = {
        try {
            FirebaseAuth.getInstance().currentUser?.uid
        } catch (_: Exception) {
            null
        }
    }
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            FirebaseApp.getInstance(),
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        authProvider()?.takeIf { it.isNotBlank() }
            ?: throw SecurityException("احراز هویت با حساب گوگل برای عملیات ابری الزامی است.")

    private val profileRecordsDelegate = FirestoreProfileRecordsDelegate(
        firestore = firestore,
        authProvider = authProvider,
        requireUserId = ::requireUserId
    )

    // ==========================================
    // 1. Buildings Collection (/buildings/{buildingId})
    // ==========================================

    fun observeBuildings(): Flow<List<FirestoreBuilding>> = callbackFlow {
        val uid = authProvider()
        if (uid.isNullOrBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val path = "buildings"
        val registration = firestore.collection(path)
            .whereArrayContains("memberUids", uid)
            .orderBy("name", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, path)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    trySend(snapshot.documents.map { FirestoreBuilding.fromDocument(it) })
                }
            }

        awaitClose { registration.remove() }
    }

    fun observeBuilding(buildingId: String): Flow<FirestoreBuilding?> = callbackFlow {
        val uid = authProvider()
        if (buildingId.isBlank() || uid.isNullOrBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }

        val path = "buildings/$buildingId"
        val registration = firestore.collection("buildings")
            .document(buildingId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.GET, path)
                    trySend(null)
                    return@addSnapshotListener
                }
                if (snapshot != null && snapshot.exists()) {
                    trySend(FirestoreBuilding.fromDocument(snapshot))
                } else {
                    trySend(null)
                }
            }

        awaitClose { registration.remove() }
    }

    suspend fun getBuilding(buildingId: String): Result<FirestoreBuilding?> {
        val path = "buildings/$buildingId"
        return try {
            requireUserId()
            val doc = firestore.collection("buildings").document(buildingId).get().await()
            if (doc.exists()) {
                Result.success(FirestoreBuilding.fromDocument(doc))
            } else {
                Result.success(null)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun saveBuilding(building: FirestoreBuilding): Result<Unit> {
        val path = "buildings/${building.id}"
        return try {
            val uid = requireUserId()
            val docRef = firestore.collection("buildings").document(building.id)
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val existingOwner = existingSnap.getString("ownerId").orEmpty()
                val existingManagers = (existingSnap.get("managerUids") as? List<*>)
                    ?.filterIsInstance<String>().orEmpty()
                val existingMembers = (existingSnap.get("memberUids") as? List<*>)
                    ?.filterIsInstance<String>().orEmpty()
                if (uid != existingOwner && uid !in existingManagers) {
                    return Result.failure(SecurityException("فقط مدیر ساختمان مجاز به ویرایش مشخصات ابری ساختمان است."))
                }
                val merged = building.copy(
                    managerUids = (building.managerUids + existingManagers + uid).distinct(),
                    memberUids = (building.memberUids + existingMembers + uid).distinct()
                )
                docRef.update(merged.toUpdateMap(uid)).await()
            } else {
                docRef.set(building.toCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBuilding(buildingId: String): Result<Unit> {
        val path = "buildings/$buildingId"
        return try {
            requireUserId()
            firestore.collection("buildings").document(buildingId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ==========================================
    // 2. Property Units Collection (/buildings/{buildingId}/units/{unitId})
    // ==========================================

    fun observeUnits(buildingId: String): Flow<List<FirestoreBuildingUnit>> = callbackFlow {
        val uid = authProvider()
        if (buildingId.isBlank() || uid.isNullOrBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val path = "buildings/$buildingId/units"
        val registration = firestore.collection("buildings")
            .document(buildingId)
            .collection("units")
            .whereArrayContains("memberUids", uid)
            .orderBy("unitNumber", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, path)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    trySend(snapshot.documents.map { FirestoreBuildingUnit.fromDocument(it) })
                }
            }

        awaitClose { registration.remove() }
    }

    fun observeUnit(buildingId: String, unitId: String): Flow<FirestoreBuildingUnit?> = callbackFlow {
        val uid = authProvider()
        if (buildingId.isBlank() || unitId.isBlank() || uid.isNullOrBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }

        val path = "buildings/$buildingId/units/$unitId"
        val registration = firestore.collection("buildings")
            .document(buildingId)
            .collection("units")
            .document(unitId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.GET, path)
                    trySend(null)
                    return@addSnapshotListener
                }
                if (snapshot != null && snapshot.exists()) {
                    trySend(FirestoreBuildingUnit.fromDocument(snapshot))
                } else {
                    trySend(null)
                }
            }

        awaitClose { registration.remove() }
    }

    suspend fun getUnit(buildingId: String, unitId: String): Result<FirestoreBuildingUnit?> {
        val path = "buildings/$buildingId/units/$unitId"
        return try {
            requireUserId()
            val doc = firestore.collection("buildings")
                .document(buildingId)
                .collection("units")
                .document(unitId)
                .get()
                .await()

            if (doc.exists()) {
                Result.success(FirestoreBuildingUnit.fromDocument(doc))
            } else {
                Result.success(null)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun saveUnit(buildingId: String, unit: FirestoreBuildingUnit): Result<Unit> {
        val path = "buildings/$buildingId/units/${unit.id}"
        return try {
            val uid = requireUserId()
            val docRef = firestore.collection("buildings")
                .document(buildingId)
                .collection("units")
                .document(unit.id)
            val existingSnap = docRef.get().await()
            val normalizedUnit = unit.copy(buildingId = buildingId)
            if (existingSnap.exists()) {
                val existingManagers = (existingSnap.get("managerUids") as? List<*>)
                    ?.filterIsInstance<String>().orEmpty()
                val existingMembers = (existingSnap.get("memberUids") as? List<*>)
                    ?.filterIsInstance<String>().orEmpty()
                docRef.update(
                    normalizedUnit.toUpdateMap(
                        authenticatedUid = uid,
                        extraManagerUids = (normalizedUnit.managerUids + existingManagers).distinct(),
                        extraMemberUids = (normalizedUnit.memberUids + existingMembers).distinct()
                    )
                ).await()
            } else {
                docRef.set(normalizedUnit.toCreateMap(authenticatedUid = uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteUnit(buildingId: String, unitId: String): Result<Unit> {
        val path = "buildings/$buildingId/units/$unitId"
        return try {
            requireUserId()
            firestore.collection("buildings")
                .document(buildingId)
                .collection("units")
                .document(unitId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ==========================================
    // 3-5. Profiles & Records (Delegated)
    // ==========================================

    suspend fun saveManagerProfile(profile: ManagerProfile): Result<Unit> =
        profileRecordsDelegate.saveManagerProfile(profile)

    suspend fun getManagerProfile(userId: String): Result<ManagerProfile?> =
        profileRecordsDelegate.getManagerProfile(userId)

    fun observeManagerProfile(userId: String): Flow<ManagerProfile?> =
        profileRecordsDelegate.observeManagerProfile(userId)

    suspend fun deleteManagerProfile(userId: String): Result<Unit> =
        profileRecordsDelegate.deleteManagerProfile(userId)

    suspend fun saveResidentProfile(profile: ResidentProfile): Result<Unit> =
        profileRecordsDelegate.saveResidentProfile(profile)

    suspend fun getResidentProfile(userId: String): Result<ResidentProfile?> =
        profileRecordsDelegate.getResidentProfile(userId)

    fun observeResidentProfile(userId: String): Flow<ResidentProfile?> =
        profileRecordsDelegate.observeResidentProfile(userId)

    fun observeResidentsForBuilding(buildingId: String): Flow<List<ResidentProfile>> =
        profileRecordsDelegate.observeResidentsForBuilding(buildingId)

    suspend fun deleteResidentProfile(userId: String): Result<Unit> =
        profileRecordsDelegate.deleteResidentProfile(userId)

    suspend fun addManagerRecord(record: ManagerRecord): Result<Unit> =
        profileRecordsDelegate.addManagerRecord(record)

    fun observeManagerRecords(buildingId: String): Flow<List<ManagerRecord>> =
        profileRecordsDelegate.observeManagerRecords(buildingId)

    suspend fun addResidentRecord(record: ResidentRecord): Result<Unit> =
        profileRecordsDelegate.addResidentRecord(record)

    fun observeResidentRecords(unitId: String): Flow<List<ResidentRecord>> =
        profileRecordsDelegate.observeResidentRecords(unitId)
}
