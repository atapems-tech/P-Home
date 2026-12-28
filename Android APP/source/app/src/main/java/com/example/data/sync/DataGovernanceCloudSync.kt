package com.example.data.sync

import android.content.Context
import android.util.Log
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.ServiceOfferEntity
import com.example.data.model.TechnicianEntity
import com.example.data.model.UnitEntity
import com.example.data.security.AccessEntitlement
import com.example.data.security.ContactGrant
import com.example.data.security.DataGovernancePolicy
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions

/**
 * همگام‌سازی ابری لایه حاکمیت داده (Firestore):
 * - buildings/{id}/settings/data_governance_policy
 * - buildings/{id}/access_entitlements/{unitId}
 * - buildings/{id}/contact_grants/{orderId}
 * - تفکیک اسناد خصوصی:
 *   - buildings/{id}/technicians/{techId}/private/contact
 *   - buildings/{id}/service_offers/{offerId}/private/details
 *   - buildings/{id}/units/{unitId}/private/pii
 *   - buildings/{id}/residents/{residentId}/private/pii
 */
object DataGovernanceCloudSync {

    private const val TAG = "DataGovernanceSync"
    const val SUBCOLLECTION_SETTINGS = "settings"
    const val DOC_DATA_GOVERNANCE_POLICY = "data_governance_policy"
    const val SUBCOLLECTION_ACCESS_ENTITLEMENTS = "access_entitlements"
    const val SUBCOLLECTION_CONTACT_GRANTS = "contact_grants"
    const val SUBCOLLECTION_PRIVATE = "private"
    const val DOC_CONTACT = "contact"
    const val DOC_DETAILS = "details"
    const val DOC_PII = "pii"

    // --- Policy ---
    fun pushPolicy(context: Context, buildingId: String, policy: DataGovernancePolicy) {
        if (buildingId.isBlank()) return
        val fs = CommunityAndFinanceCloudSync.resolveFirestore(context)
        val uid = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull().orEmpty()
        val updatedAt = if (policy.updatedAt > 0L) policy.updatedAt else System.currentTimeMillis()
        val data = hashMapOf<String, Any?>(
            "buildingId" to buildingId,
            "updatedBy" to uid,
            "requireRegistrationFeeForOffers" to policy.requireRegistrationFeeForOffers,
            "requireRegistrationFeeForTechPhone" to policy.requireRegistrationFeeForTechPhone,
            "requireActiveOrderForTechPhone" to policy.requireActiveOrderForTechPhone,
            "registrationFeeAmount" to policy.registrationFeeAmount,
            "postOrderContactGraceHours" to policy.postOrderContactGraceHours,
            "hideOtherUnitsPiiFromResidents" to policy.hideOtherUnitsPiiFromResidents,
            "updatedAt" to updatedAt
        )
        OfflineSyncQueueStore.pushOrEnqueue(
            context = context,
            firestore = fs,
            buildingId = buildingId,
            domain = "سیاست داده",
            relativeDocPath = "$SUBCOLLECTION_SETTINGS/$DOC_DATA_GOVERNANCE_POLICY",
            payload = data,
            clientUpdatedAt = updatedAt
        )
    }

    fun observePolicy(
        context: Context,
        buildingId: String,
        onRemotePolicy: (DataGovernancePolicy) -> Unit
    ): ListenerRegistration? {
        if (buildingId.isBlank()) return null
        val fs = CommunityAndFinanceCloudSync.resolveFirestore(context) ?: return null
        return runCatching {
            fs.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(SUBCOLLECTION_SETTINGS)
                .document(DOC_DATA_GOVERNANCE_POLICY)
                .addSnapshotListener { snap, error ->
                    if (error != null || snap == null || !snap.exists()) return@addSnapshotListener
                    mapDocToPolicy(snap)?.let(onRemotePolicy)
                }
        }.getOrNull()
    }

    // --- Entitlements ---
    fun pushEntitlement(context: Context, buildingId: String, entitlement: AccessEntitlement) {
        if (buildingId.isBlank() || entitlement.unitId.isBlank()) return
        val fs = CommunityAndFinanceCloudSync.resolveFirestore(context)
        val uid = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull().orEmpty()
        val updatedAt = if (entitlement.updatedAt > 0L) entitlement.updatedAt else System.currentTimeMillis()
        val data = hashMapOf<String, Any?>(
            "buildingId" to buildingId,
            "unitId" to entitlement.unitId,
            "userId" to entitlement.userId,
            "registrationFeePaid" to entitlement.registrationFeePaid,
            "approvedAt" to entitlement.approvedAt,
            "approvedBy" to entitlement.approvedBy,
            "approvedByUid" to uid,
            "paymentReceiptId" to entitlement.paymentReceiptId,
            "updatedAt" to updatedAt
        )
        OfflineSyncQueueStore.pushOrEnqueue(
            context = context,
            firestore = fs,
            buildingId = buildingId,
            domain = "وضعیت ثبت‌نام",
            relativeDocPath = "$SUBCOLLECTION_ACCESS_ENTITLEMENTS/${entitlement.unitId}",
            payload = data,
            clientUpdatedAt = updatedAt
        )
    }

    fun observeEntitlements(
        context: Context,
        buildingId: String,
        onRemoteEntitlement: (AccessEntitlement) -> Unit
    ): ListenerRegistration? {
        if (buildingId.isBlank()) return null
        val fs = CommunityAndFinanceCloudSync.resolveFirestore(context) ?: return null
        return runCatching {
            fs.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(SUBCOLLECTION_ACCESS_ENTITLEMENTS)
                .addSnapshotListener { snap, error ->
                    if (error != null || snap == null) return@addSnapshotListener
                    snap.documents.forEach { doc ->
                        mapDocToEntitlement(doc)?.let(onRemoteEntitlement)
                    }
                }
        }.getOrNull()
    }

    // --- Contact Grants ---
    fun pushContactGrant(context: Context, buildingId: String, grant: ContactGrant) {
        if (buildingId.isBlank() || grant.orderId.isBlank()) return
        val fs = CommunityAndFinanceCloudSync.resolveFirestore(context)
        val updatedAt = if (grant.updatedAt > 0L) grant.updatedAt else System.currentTimeMillis()
        val data = hashMapOf<String, Any?>(
            "buildingId" to buildingId,
            "orderId" to grant.orderId,
            "unitId" to grant.unitId,
            "residentUid" to grant.residentUid,
            "technicianId" to grant.technicianId,
            "technicianName" to grant.technicianName,
            "isActive" to grant.isActive,
            "expiresAt" to grant.expiresAt,
            "updatedAt" to updatedAt
        )
        OfflineSyncQueueStore.pushOrEnqueue(
            context = context,
            firestore = fs,
            buildingId = buildingId,
            domain = "مجوز تماس",
            relativeDocPath = "$SUBCOLLECTION_CONTACT_GRANTS/${grant.orderId}",
            payload = data,
            clientUpdatedAt = updatedAt
        )
    }

    fun observeContactGrants(
        context: Context,
        buildingId: String,
        onRemoteGrant: (ContactGrant) -> Unit
    ): ListenerRegistration? {
        if (buildingId.isBlank()) return null
        val fs = CommunityAndFinanceCloudSync.resolveFirestore(context) ?: return null
        return runCatching {
            fs.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(SUBCOLLECTION_CONTACT_GRANTS)
                .addSnapshotListener { snap, error ->
                    if (error != null || snap == null) return@addSnapshotListener
                    snap.documents.forEach { doc ->
                        mapDocToContactGrant(doc)?.let(onRemoteGrant)
                    }
                }
        }.getOrNull()
    }

    // --- Protected Split Sub-Documents ---
    fun pushTechnicianPrivateContact(context: Context, buildingId: String, tech: TechnicianEntity) {
        if (buildingId.isBlank() || tech.id.isBlank()) return
        val fs = CommunityAndFinanceCloudSync.resolveFirestore(context) ?: return
        val data = hashMapOf<String, Any>(
            "technicianId" to tech.id,
            "phoneNumber" to tech.phoneNumber,
            "updatedAt" to System.currentTimeMillis()
        )
        runCatching {
            fs.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection("technicians")
                .document(tech.id)
                .collection(SUBCOLLECTION_PRIVATE)
                .document(DOC_CONTACT)
                .set(data, SetOptions.merge())
                .addOnFailureListener { Log.w(TAG, "pushTechnicianPrivateContact failed: ${it.message}") }
        }
    }

    fun pushServiceOfferPrivateDetails(context: Context, buildingId: String, offer: ServiceOfferEntity) {
        if (buildingId.isBlank() || offer.id.isBlank()) return
        val fs = CommunityAndFinanceCloudSync.resolveFirestore(context) ?: return
        val data = hashMapOf<String, Any>(
            "offerId" to offer.id,
            "technicianId" to offer.technicianId,
            "technicianPhone" to offer.technicianPhone,
            "promoCode" to offer.promoCode,
            "discountedPrice" to offer.discountedPrice,
            "termsNote" to offer.termsNote,
            "updatedAt" to System.currentTimeMillis()
        )
        runCatching {
            fs.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection("service_offers")
                .document(offer.id)
                .collection(SUBCOLLECTION_PRIVATE)
                .document(DOC_DETAILS)
                .set(data, SetOptions.merge())
                .addOnFailureListener { Log.w(TAG, "pushServiceOfferPrivateDetails failed: ${it.message}") }
        }
    }

    fun pushUnitPrivatePii(context: Context, buildingId: String, unit: UnitEntity) {
        if (buildingId.isBlank() || unit.id.isBlank()) return
        val fs = CommunityAndFinanceCloudSync.resolveFirestore(context) ?: return
        val data = hashMapOf<String, Any>(
            "unitId" to unit.id,
            "residentName" to unit.residentName,
            "residentPhone" to unit.residentPhone,
            "currentDebt" to unit.currentDebt,
            "secretAccessKey" to unit.secretAccessKey,
            "updatedAt" to System.currentTimeMillis()
        )
        runCatching {
            fs.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection("units")
                .document(unit.id)
                .collection(SUBCOLLECTION_PRIVATE)
                .document(DOC_PII)
                .set(data, SetOptions.merge())
                .addOnFailureListener { Log.w(TAG, "pushUnitPrivatePii failed: ${it.message}") }
        }
    }

    fun pushResidentPrivatePii(context: Context, buildingId: String, resident: ResidentInfoEntity) {
        if (buildingId.isBlank() || resident.id.isBlank()) return
        val fs = CommunityAndFinanceCloudSync.resolveFirestore(context) ?: return
        val data = hashMapOf<String, Any>(
            "residentId" to resident.id,
            "unitNumber" to resident.unitNumber,
            "fullName" to resident.fullName,
            "phoneNumber" to resident.phoneNumber,
            "nationalId" to resident.nationalId,
            "emergencyContact" to resident.emergencyContact,
            "vehiclePlate" to resident.vehiclePlate,
            "updatedAt" to System.currentTimeMillis()
        )
        runCatching {
            fs.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection("residents")
                .document(resident.id)
                .collection(SUBCOLLECTION_PRIVATE)
                .document(DOC_PII)
                .set(data, SetOptions.merge())
                .addOnFailureListener { Log.w(TAG, "pushResidentPrivatePii failed: ${it.message}") }
        }
    }

    private fun mapDocToPolicy(doc: DocumentSnapshot): DataGovernancePolicy? = runCatching {
        DataGovernancePolicy(
            requireRegistrationFeeForOffers = doc.getBoolean("requireRegistrationFeeForOffers") ?: true,
            requireRegistrationFeeForTechPhone = doc.getBoolean("requireRegistrationFeeForTechPhone") ?: true,
            requireActiveOrderForTechPhone = doc.getBoolean("requireActiveOrderForTechPhone") ?: true,
            registrationFeeAmount = doc.getLong("registrationFeeAmount") ?: 500_000L,
            postOrderContactGraceHours = (doc.getLong("postOrderContactGraceHours") ?: 48L).toInt(),
            hideOtherUnitsPiiFromResidents = doc.getBoolean("hideOtherUnitsPiiFromResidents") ?: true,
            updatedAt = doc.getLong("updatedAt") ?: 0L
        )
    }.getOrNull()

    private fun mapDocToEntitlement(doc: DocumentSnapshot): AccessEntitlement? = runCatching {
        val unitId = doc.getString("unitId").orEmpty().ifBlank { doc.id }
        if (unitId.isBlank()) return null
        AccessEntitlement(
            unitId = unitId,
            userId = doc.getString("userId").orEmpty(),
            registrationFeePaid = doc.getBoolean("registrationFeePaid") ?: false,
            approvedAt = doc.getLong("approvedAt") ?: 0L,
            approvedBy = doc.getString("approvedBy").orEmpty(),
            paymentReceiptId = doc.getString("paymentReceiptId").orEmpty(),
            updatedAt = doc.getLong("updatedAt") ?: 0L
        )
    }.getOrNull()

    private fun mapDocToContactGrant(doc: DocumentSnapshot): ContactGrant? = runCatching {
        val orderId = doc.getString("orderId").orEmpty().ifBlank { doc.id }
        if (orderId.isBlank()) return null
        ContactGrant(
            orderId = orderId,
            unitId = doc.getString("unitId").orEmpty(),
            residentUid = doc.getString("residentUid").orEmpty(),
            technicianId = doc.getString("technicianId").orEmpty(),
            technicianName = doc.getString("technicianName").orEmpty(),
            technicianPhone = doc.getString("technicianPhone").orEmpty(),
            isActive = doc.getBoolean("isActive") ?: false,
            expiresAt = doc.getLong("expiresAt") ?: 0L,
            updatedAt = doc.getLong("updatedAt") ?: 0L
        )
    }.getOrNull()
}
