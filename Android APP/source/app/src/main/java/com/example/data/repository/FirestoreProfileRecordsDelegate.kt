package com.example.data.repository

import com.example.data.model.ManagerProfile
import com.example.data.model.ManagerRecord
import com.example.data.model.ResidentProfile
import com.example.data.model.ResidentRecord
import com.example.util.OperationType
import com.example.util.handleFirestoreError
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * نماینده عملیات پروفایل‌ها و سوابق ابری مدیر و ساکنان در Firestore
 */
internal class FirestoreProfileRecordsDelegate(
    private val firestore: FirebaseFirestore,
    private val authProvider: () -> String?,
    private val requireUserId: () -> String
) {
    suspend fun saveManagerProfile(profile: ManagerProfile): Result<Unit> {
        val targetUid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "managers/$targetUid"
        return try {
            val docRef = firestore.collection("managers").document(targetUid)
            val existingSnap = docRef.get().await()
            val normalized = profile.copy(userId = targetUid, role = "MANAGER")
            if (existingSnap.exists()) docRef.update(normalized.toUpdateMap()).await()
            else docRef.set(normalized.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun getManagerProfile(userId: String): Result<ManagerProfile?> {
        val path = "managers/$userId"
        return try {
            requireUserId()
            val doc = firestore.collection("managers").document(userId).get().await()
            Result.success(if (doc.exists()) ManagerProfile.fromDocument(doc) else null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    fun observeManagerProfile(userId: String): Flow<ManagerProfile?> = callbackFlow {
        val uid = authProvider()
        if (userId.isBlank() || uid.isNullOrBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val path = "managers/$userId"
        val registration = firestore.collection("managers").document(userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.GET, path)
                    trySend(null)
                    return@addSnapshotListener
                }
                trySend(if (snapshot != null && snapshot.exists()) ManagerProfile.fromDocument(snapshot) else null)
            }
        awaitClose { registration.remove() }
    }

    suspend fun deleteManagerProfile(userId: String): Result<Unit> {
        val path = "managers/$userId"
        return try {
            requireUserId()
            firestore.collection("managers").document(userId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveResidentProfile(profile: ResidentProfile): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val targetUserId = profile.userId.ifBlank { uid }
        val path = "residents/$targetUserId"
        return try {
            val docRef = firestore.collection("residents").document(targetUserId)
            val existingSnap = docRef.get().await()
            val normalized = profile.copy(userId = targetUserId, role = "RESIDENT")
            if (existingSnap.exists()) docRef.update(normalized.toUpdateMap()).await()
            else docRef.set(normalized.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun getResidentProfile(userId: String): Result<ResidentProfile?> {
        val path = "residents/$userId"
        return try {
            requireUserId()
            val doc = firestore.collection("residents").document(userId).get().await()
            Result.success(if (doc.exists()) ResidentProfile.fromDocument(doc) else null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    fun observeResidentProfile(userId: String): Flow<ResidentProfile?> = callbackFlow {
        val uid = authProvider()
        if (userId.isBlank() || uid.isNullOrBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val path = "residents/$userId"
        val registration = firestore.collection("residents").document(userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.GET, path)
                    trySend(null)
                    return@addSnapshotListener
                }
                trySend(if (snapshot != null && snapshot.exists()) ResidentProfile.fromDocument(snapshot) else null)
            }
        awaitClose { registration.remove() }
    }

    fun observeResidentsForBuilding(buildingId: String): Flow<List<ResidentProfile>> = callbackFlow {
        val uid = authProvider()
        if (buildingId.isBlank() || uid.isNullOrBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val path = "residents"
        val registration = firestore.collection(path)
            .whereEqualTo("buildingId", buildingId)
            .whereArrayContains("managerUids", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, path)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                if (snapshot != null) trySend(snapshot.documents.map { ResidentProfile.fromDocument(it) })
            }
        awaitClose { registration.remove() }
    }

    suspend fun deleteResidentProfile(userId: String): Result<Unit> {
        val path = "residents/$userId"
        return try {
            requireUserId()
            firestore.collection("residents").document(userId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addManagerRecord(record: ManagerRecord): Result<Unit> {
        val path = "manager_records/${record.recordId}"
        return try {
            val uid = requireUserId()
            firestore.collection("manager_records").document(record.recordId).set(record.toCreateMap(uid)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeManagerRecords(buildingId: String): Flow<List<ManagerRecord>> = callbackFlow {
        val uid = authProvider()
        if (buildingId.isBlank() || uid.isNullOrBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val path = "manager_records"
        val registration = firestore.collection(path)
            .whereEqualTo("buildingId", buildingId)
            .whereArrayContains("managerUids", uid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, path)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val records = snapshot.documents.map { doc ->
                        val data = doc.data ?: emptyMap<String, Any>()
                        ManagerRecord(
                            recordId = doc.id,
                            buildingId = data["buildingId"] as? String ?: "",
                            managerUids = (data["managerUids"] as? List<*>)?.filterIsInstance<String>().orEmpty(),
                            type = data["type"] as? String ?: "EXPENSE",
                            title = data["title"] as? String ?: "",
                            amount = (data["amount"] as? Number)?.toLong() ?: 0L,
                            createdBy = data["createdBy"] as? String ?: "",
                            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        )
                    }
                    trySend(records)
                }
            }
        awaitClose { registration.remove() }
    }

    suspend fun addResidentRecord(record: ResidentRecord): Result<Unit> {
        val path = "resident_records/${record.recordId}"
        return try {
            val uid = requireUserId()
            firestore.collection("resident_records").document(record.recordId).set(record.toCreateMap(uid)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeResidentRecords(unitId: String): Flow<List<ResidentRecord>> = callbackFlow {
        val uid = authProvider()
        if (unitId.isBlank() || uid.isNullOrBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val path = "resident_records"
        val registration = firestore.collection(path)
            .whereEqualTo("unitId", unitId)
            .whereEqualTo("userId", uid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, path)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val records = snapshot.documents.map { doc ->
                        val data = doc.data ?: emptyMap<String, Any>()
                        ResidentRecord(
                            recordId = doc.id,
                            userId = data["userId"] as? String ?: "",
                            unitId = data["unitId"] as? String ?: "",
                            buildingId = data["buildingId"] as? String ?: "",
                            managerUids = (data["managerUids"] as? List<*>)?.filterIsInstance<String>().orEmpty(),
                            type = data["type"] as? String ?: "TICKET",
                            details = data["details"] as? String ?: "",
                            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        )
                    }
                    trySend(records)
                }
            }
        awaitClose { registration.remove() }
    }
}
