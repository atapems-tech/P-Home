package com.example.data.sync

import android.content.Context
import android.util.Log
import com.example.data.repository.BuildingDocumentItem
import com.example.data.repository.EmergencyContactItem
import com.example.data.repository.HandoverChecklistItem
import com.example.data.repository.RecurringExpenseTemplate
import com.example.data.repository.ReserveFundSettings
import com.example.data.repository.UnitDebtSplit
import com.example.data.repository.UnitHandoverRecord
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions

/**
 * همگام‌سازی زنده و ابری Firestore برای:
 * - صندوق عمرانی و ذخیره ساختمان (buildings/{id}/settings/reserve_fund)
 * - الگوهای هزینه‌های ثابت ماهانه (buildings/{id}/recurring_templates/{templateId})
 * - تفکیک بدهی مالک و مستاجر (buildings/{id}/debt_splits/{unitId})
 * - دفترچه تلفن تعمیرکاران اختصاصی (buildings/{id}/emergency_contacts/{contactId})
 * - چک‌لیست تحویل واحد (buildings/{id}/handover_records/{unitId})
 * - آرشیو اساسنامه و صورت‌جلسات هیئت‌مدیره (buildings/{id}/documents/{documentId})
 */
object OperationsAndAccountingCloudSync {

    private const val TAG = "OpsAcctCloudSync"
    const val DOC_RESERVE_FUND = "reserve_fund"
    const val SUB_RECURRING_TEMPLATES = "recurring_templates"
    const val SUB_DEBT_SPLITS = "debt_splits"
    const val SUB_EMERGENCY_CONTACTS = "emergency_contacts"
    const val SUB_HANDOVER_RECORDS = "handover_records"
    const val SUB_DOCUMENTS = "documents"

    private fun buildingRef(context: Context, buildingId: String) =
        CommunityAndFinanceCloudSync.resolveFirestore(context)
            ?.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
            ?.document(buildingId)

    // --- Reserve Fund Settings ---
    fun pushReserveFund(context: Context, buildingId: String, settings: ReserveFundSettings) {
        if (buildingId.isBlank()) return
        val fs = CommunityAndFinanceCloudSync.resolveFirestore(context)
        val uid = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull().orEmpty()
        val updatedAt = if (settings.updatedAt > 0L) settings.updatedAt else System.currentTimeMillis()
        val data = hashMapOf<String, Any?>(
            "buildingId" to buildingId,
            "updatedBy" to uid,
            "allocationPercent" to settings.allocationPercent,
            "targetAmount" to settings.targetAmount,
            "openingReserveBalance" to settings.openingReserveBalance,
            "manualAdjustment" to settings.manualAdjustment,
            "lastChargeIssuedMonth" to settings.lastChargeIssuedMonth,
            "lastLateFeeAppliedMonth" to settings.lastLateFeeAppliedMonth,
            "updatedAt" to updatedAt
        )
        OfflineSyncQueueStore.pushOrEnqueue(
            context = context,
            firestore = fs,
            buildingId = buildingId,
            domain = "صندوق ذخیره",
            relativeDocPath = "${CommunityAndFinanceCloudSync.SUBCOLLECTION_SETTINGS}/$DOC_RESERVE_FUND",
            payload = data,
            clientUpdatedAt = updatedAt
        )
    }

    fun observeReserveFund(
        context: Context,
        buildingId: String,
        onRemote: (ReserveFundSettings) -> Unit
    ): ListenerRegistration? {
        if (buildingId.isBlank()) return null
        val ref = buildingRef(context, buildingId) ?: return null
        return runCatching {
            ref.collection(CommunityAndFinanceCloudSync.SUBCOLLECTION_SETTINGS)
                .document(DOC_RESERVE_FUND)
                .addSnapshotListener { snap, error ->
                    if (error != null || snap == null || !snap.exists()) return@addSnapshotListener
                    mapDocToReserveFund(snap)?.let(onRemote)
                }
        }.getOrNull()
    }

    fun mapDocToReserveFund(doc: DocumentSnapshot): ReserveFundSettings? = try {
        ReserveFundSettings(
            allocationPercent = (doc.getDouble("allocationPercent") ?: 15.0).coerceIn(0.0, 80.0),
            targetAmount = (doc.getLong("targetAmount") ?: 0L).coerceAtLeast(0L),
            openingReserveBalance = (doc.getLong("openingReserveBalance") ?: 0L).coerceAtLeast(0L),
            manualAdjustment = doc.getLong("manualAdjustment") ?: 0L,
            lastChargeIssuedMonth = doc.getString("lastChargeIssuedMonth").orEmpty(),
            lastLateFeeAppliedMonth = doc.getString("lastLateFeeAppliedMonth").orEmpty(),
            updatedAt = doc.getLong("updatedAt") ?: 0L
        )
    } catch (_: Throwable) {
        null
    }

    // --- Recurring Templates ---
    fun pushRecurringTemplate(context: Context, buildingId: String, template: RecurringExpenseTemplate) {
        if (buildingId.isBlank() || template.id.isBlank()) return
        val updatedAt = if (template.updatedAt > 0L) template.updatedAt else System.currentTimeMillis()
        val data = hashMapOf<String, Any?>(
            "id" to template.id,
            "buildingId" to buildingId,
            "title" to template.title,
            "category" to template.category,
            "defaultAmount" to template.defaultAmount,
            "vendorName" to template.vendorName,
            "note" to template.note,
            "lastIssuedJalaliMonth" to template.lastIssuedJalaliMonth,
            "updatedAt" to updatedAt
        )
        OfflineSyncQueueStore.pushOrEnqueue(
            context = context,
            firestore = CommunityAndFinanceCloudSync.resolveFirestore(context),
            buildingId = buildingId,
            domain = "هزینه‌های ثابت",
            relativeDocPath = "$SUB_RECURRING_TEMPLATES/${template.id}",
            payload = data,
            clientUpdatedAt = updatedAt
        )
    }

    fun deleteRemoteRecurringTemplate(context: Context, buildingId: String, templateId: String) {
        if (buildingId.isBlank() || templateId.isBlank()) return
        OfflineSyncQueueStore.deleteOrEnqueue(
            context = context,
            firestore = CommunityAndFinanceCloudSync.resolveFirestore(context),
            buildingId = buildingId,
            domain = "هزینه‌های ثابت",
            relativeDocPath = "$SUB_RECURRING_TEMPLATES/$templateId"
        )
    }

    fun observeRecurringTemplates(
        context: Context,
        buildingId: String,
        onRemote: (List<RecurringExpenseTemplate>) -> Unit
    ): ListenerRegistration? {
        if (buildingId.isBlank()) return null
        val ref = buildingRef(context, buildingId) ?: return null
        return runCatching {
            ref.collection(SUB_RECURRING_TEMPLATES).addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                onRemote(snap.documents.mapNotNull { mapDocToTemplate(buildingId, it) })
            }
        }.getOrNull()
    }

    fun mapDocToTemplate(buildingId: String, doc: DocumentSnapshot): RecurringExpenseTemplate? {
        return try {
            val title = doc.getString("title").orEmpty()
            if (title.isBlank()) return null
            RecurringExpenseTemplate(
                id = doc.id,
                buildingId = doc.getString("buildingId") ?: buildingId,
                title = title,
                category = doc.getString("category") ?: "FACILITIES",
                defaultAmount = doc.getLong("defaultAmount") ?: 0L,
                vendorName = doc.getString("vendorName").orEmpty(),
                note = doc.getString("note").orEmpty(),
                lastIssuedJalaliMonth = doc.getString("lastIssuedJalaliMonth").orEmpty(),
                updatedAt = doc.getLong("updatedAt") ?: 0L
            )
        } catch (_: Throwable) {
            null
        }
    }

    // --- Owner / Tenant Debt Splits ---
    fun pushDebtSplit(context: Context, buildingId: String, split: UnitDebtSplit) {
        if (buildingId.isBlank() || split.unitId.isBlank()) return
        val updatedAt = if (split.updatedAt > 0L) split.updatedAt else System.currentTimeMillis()
        val data = hashMapOf<String, Any?>(
            "buildingId" to buildingId,
            "unitId" to split.unitId,
            "ownerDebt" to split.ownerDebt,
            "tenantDebt" to split.tenantDebt,
            "ownerName" to split.ownerName,
            "tenantName" to split.tenantName,
            "ownerPhone" to split.ownerPhone,
            "ownerNationalId" to split.ownerNationalId,
            "ownershipSharePercent" to split.ownershipSharePercent,
            "tenantPhone" to split.tenantPhone,
            "occupancyType" to split.occupancyType,
            "parkingCount" to split.parkingCount,
            "storageUnitNumber" to split.storageUnitNumber,
            "notes" to split.notes,
            "updatedAt" to updatedAt
        )
        OfflineSyncQueueStore.pushOrEnqueue(
            context = context,
            firestore = CommunityAndFinanceCloudSync.resolveFirestore(context),
            buildingId = buildingId,
            domain = "تفکیک بدهی",
            relativeDocPath = "$SUB_DEBT_SPLITS/${split.unitId}",
            payload = data,
            clientUpdatedAt = updatedAt
        )
    }

    fun observeDebtSplits(
        context: Context,
        buildingId: String,
        onRemote: (Map<String, UnitDebtSplit>) -> Unit
    ): ListenerRegistration? {
        if (buildingId.isBlank()) return null
        val ref = buildingRef(context, buildingId) ?: return null
        return runCatching {
            ref.collection(SUB_DEBT_SPLITS).addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                val map = snap.documents.mapNotNull { mapDocToDebtSplit(it) }.associateBy { it.unitId }
                onRemote(map)
            }
        }.getOrNull()
    }

    fun mapDocToDebtSplit(doc: DocumentSnapshot): UnitDebtSplit? = try {
        UnitDebtSplit(
            unitId = doc.getString("unitId")?.takeIf { it.isNotBlank() } ?: doc.id,
            ownerDebt = doc.getLong("ownerDebt") ?: 0L,
            tenantDebt = doc.getLong("tenantDebt") ?: 0L,
            ownerName = doc.getString("ownerName").orEmpty(),
            tenantName = doc.getString("tenantName").orEmpty(),
            ownerPhone = doc.getString("ownerPhone").orEmpty(),
            ownerNationalId = doc.getString("ownerNationalId").orEmpty(),
            ownershipSharePercent = (doc.getDouble("ownershipSharePercent") ?: 100.0).coerceIn(0.0, 100.0),
            tenantPhone = doc.getString("tenantPhone").orEmpty(),
            occupancyType = doc.getString("occupancyType")?.takeIf { it.isNotBlank() }
                ?: UnitDebtSplit.OCCUPANCY_OWNER_RESIDENT,
            parkingCount = (doc.getLong("parkingCount")?.toInt() ?: 0).coerceIn(0, 20),
            storageUnitNumber = doc.getString("storageUnitNumber").orEmpty(),
            notes = doc.getString("notes").orEmpty(),
            updatedAt = doc.getLong("updatedAt") ?: 0L
        )
    } catch (_: Throwable) {
        null
    }

    // --- Custom Emergency Contacts ---
    fun pushEmergencyContact(context: Context, buildingId: String, contact: EmergencyContactItem) {
        if (buildingId.isBlank() || contact.id.isBlank() || contact.isBuiltIn) return
        val updatedAt = if (contact.updatedAt > 0L) contact.updatedAt else System.currentTimeMillis()
        val data = hashMapOf<String, Any?>(
            "id" to contact.id,
            "buildingId" to buildingId,
            "title" to contact.title,
            "category" to contact.category,
            "phoneNumber" to contact.phoneNumber,
            "note" to contact.note,
            "updatedAt" to updatedAt
        )
        OfflineSyncQueueStore.pushOrEnqueue(
            context = context,
            firestore = CommunityAndFinanceCloudSync.resolveFirestore(context),
            buildingId = buildingId,
            domain = "تماس‌های ضروری",
            relativeDocPath = "$SUB_EMERGENCY_CONTACTS/${contact.id}",
            payload = data,
            clientUpdatedAt = updatedAt
        )
    }

    fun deleteRemoteEmergencyContact(context: Context, buildingId: String, contactId: String) {
        if (buildingId.isBlank() || contactId.isBlank()) return
        OfflineSyncQueueStore.deleteOrEnqueue(
            context = context,
            firestore = CommunityAndFinanceCloudSync.resolveFirestore(context),
            buildingId = buildingId,
            domain = "تماس‌های ضروری",
            relativeDocPath = "$SUB_EMERGENCY_CONTACTS/$contactId"
        )
    }

    fun observeEmergencyContacts(
        context: Context,
        buildingId: String,
        onRemote: (List<EmergencyContactItem>) -> Unit
    ): ListenerRegistration? {
        if (buildingId.isBlank()) return null
        val ref = buildingRef(context, buildingId) ?: return null
        return runCatching {
            ref.collection(SUB_EMERGENCY_CONTACTS).addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                onRemote(snap.documents.mapNotNull { mapDocToContact(buildingId, it) })
            }
        }.getOrNull()
    }

    fun mapDocToContact(buildingId: String, doc: DocumentSnapshot): EmergencyContactItem? {
        return try {
            val title = doc.getString("title").orEmpty()
            val phone = doc.getString("phoneNumber").orEmpty()
            if (title.isBlank() || phone.isBlank()) return null
            EmergencyContactItem(
                id = doc.id,
                buildingId = doc.getString("buildingId") ?: buildingId,
                title = title,
                category = doc.getString("category") ?: "TECHNICIAN",
                phoneNumber = phone,
                note = doc.getString("note").orEmpty(),
                isBuiltIn = false,
                updatedAt = doc.getLong("updatedAt") ?: 0L
            )
        } catch (_: Throwable) {
            null
        }
    }

    // --- Unit Handover Checklists ---
    fun pushHandoverRecord(context: Context, buildingId: String, record: UnitHandoverRecord) {
        if (buildingId.isBlank() || record.unitId.isBlank()) return
        val updatedAt = if (record.updatedAt > 0L) record.updatedAt else System.currentTimeMillis()
        val itemsPayload = record.items.map {
            mapOf("id" to it.id, "label" to it.label, "isChecked" to it.isChecked, "note" to it.note)
        }
        val data = hashMapOf<String, Any?>(
            "buildingId" to buildingId,
            "unitId" to record.unitId,
            "handoverType" to record.handoverType,
            "dateJalali" to record.dateJalali,
            "waterMeter" to record.waterMeter,
            "electricityMeter" to record.electricityMeter,
            "gasMeter" to record.gasMeter,
            "keysCount" to record.keysCount,
            "remotesCount" to record.remotesCount,
            "debtCleared" to record.debtCleared,
            "notes" to record.notes,
            "items" to itemsPayload,
            "updatedAt" to updatedAt
        )
        OfflineSyncQueueStore.pushOrEnqueue(
            context = context,
            firestore = CommunityAndFinanceCloudSync.resolveFirestore(context),
            buildingId = buildingId,
            domain = "تحویل واحد",
            relativeDocPath = "$SUB_HANDOVER_RECORDS/${record.unitId}",
            payload = data,
            clientUpdatedAt = updatedAt
        )
    }

    fun observeHandoverRecords(
        context: Context,
        buildingId: String,
        onRemote: (Map<String, UnitHandoverRecord>) -> Unit
    ): ListenerRegistration? {
        if (buildingId.isBlank()) return null
        val ref = buildingRef(context, buildingId) ?: return null
        return runCatching {
            ref.collection(SUB_HANDOVER_RECORDS).addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                val map = snap.documents.mapNotNull { mapDocToHandover(it) }.associateBy { it.unitId }
                onRemote(map)
            }
        }.getOrNull()
    }

    fun mapDocToHandover(doc: DocumentSnapshot): UnitHandoverRecord? = try {
        val rawItems = doc.get("items") as? List<*> ?: emptyList<Any>()
        val items = rawItems.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            val id = m["id"]?.toString().orEmpty()
            val label = m["label"]?.toString().orEmpty()
            if (id.isBlank() || label.isBlank()) null
            else HandoverChecklistItem(
                id = id,
                label = label,
                isChecked = m["isChecked"] as? Boolean ?: false,
                note = m["note"]?.toString().orEmpty()
            )
        }.ifEmpty { UnitHandoverRecord.defaultChecklistItems() }

        UnitHandoverRecord(
            unitId = doc.getString("unitId")?.takeIf { it.isNotBlank() } ?: doc.id,
            handoverType = doc.getString("handoverType") ?: UnitHandoverRecord.TYPE_MOVE_IN,
            dateJalali = doc.getString("dateJalali").orEmpty(),
            waterMeter = doc.getString("waterMeter").orEmpty(),
            electricityMeter = doc.getString("electricityMeter").orEmpty(),
            gasMeter = doc.getString("gasMeter").orEmpty(),
            keysCount = (doc.getLong("keysCount") ?: 2L).toInt(),
            remotesCount = (doc.getLong("remotesCount") ?: 1L).toInt(),
            debtCleared = doc.getBoolean("debtCleared") ?: false,
            notes = doc.getString("notes").orEmpty(),
            items = items,
            updatedAt = doc.getLong("updatedAt") ?: 0L
        )
    } catch (_: Throwable) {
        null
    }

    // --- Building Bylaws & Meeting Minutes Archive ---
    fun pushDocument(context: Context, buildingId: String, doc: BuildingDocumentItem) {
        if (buildingId.isBlank() || doc.id.isBlank()) return
        val updatedAt = if (doc.updatedAt > 0L) doc.updatedAt else System.currentTimeMillis()
        val data = hashMapOf<String, Any?>(
            "id" to doc.id,
            "buildingId" to buildingId,
            "title" to doc.title,
            "category" to doc.category,
            "dateJalali" to doc.dateJalali,
            "summary" to doc.summary,
            "content" to doc.content,
            "isPinned" to doc.isPinned,
            "updatedAt" to updatedAt
        )
        OfflineSyncQueueStore.pushOrEnqueue(
            context = context,
            firestore = CommunityAndFinanceCloudSync.resolveFirestore(context),
            buildingId = buildingId,
            domain = "آرشیو اسناد",
            relativeDocPath = "$SUB_DOCUMENTS/${doc.id}",
            payload = data,
            clientUpdatedAt = updatedAt
        )
    }

    fun deleteRemoteDocument(context: Context, buildingId: String, documentId: String) {
        if (buildingId.isBlank() || documentId.isBlank()) return
        OfflineSyncQueueStore.deleteOrEnqueue(
            context = context,
            firestore = CommunityAndFinanceCloudSync.resolveFirestore(context),
            buildingId = buildingId,
            domain = "آرشیو اسناد",
            relativeDocPath = "$SUB_DOCUMENTS/$documentId"
        )
    }

    fun observeDocuments(
        context: Context,
        buildingId: String,
        onRemote: (List<BuildingDocumentItem>) -> Unit
    ): ListenerRegistration? {
        if (buildingId.isBlank()) return null
        val ref = buildingRef(context, buildingId) ?: return null
        return runCatching {
            ref.collection(SUB_DOCUMENTS).addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                onRemote(snap.documents.mapNotNull { mapDocToDocument(buildingId, it) })
            }
        }.getOrNull()
    }

    fun mapDocToDocument(buildingId: String, doc: DocumentSnapshot): BuildingDocumentItem? {
        return try {
            val title = doc.getString("title").orEmpty()
            val content = doc.getString("content").orEmpty()
            if (title.isBlank() || content.isBlank()) return null
            BuildingDocumentItem(
                id = doc.id,
                buildingId = doc.getString("buildingId") ?: buildingId,
                title = title,
                category = doc.getString("category") ?: BuildingDocumentItem.CAT_MINUTES,
                dateJalali = doc.getString("dateJalali").orEmpty(),
                summary = doc.getString("summary").orEmpty(),
                content = content,
                isPinned = doc.getBoolean("isPinned") ?: false,
                updatedAt = doc.getLong("updatedAt") ?: 0L
            )
        } catch (_: Throwable) {
            null
        }
    }
}
