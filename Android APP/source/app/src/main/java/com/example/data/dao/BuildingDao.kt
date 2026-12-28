package com.example.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.model.AnnouncementEntity
import com.example.data.model.AuditLogEntity
import com.example.data.model.BuildingEntity
import com.example.data.model.BuildingWithDetails
import com.example.data.model.ChargeRuleEntity
import com.example.data.model.ExpenseEntity
import com.example.data.model.FinancialPeriodEntity
import com.example.data.model.BuildingConfigEntity
import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderStatus
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.TechnicianEntity
import com.example.data.model.TechnicianOfferStatus
import com.example.data.model.UnitEntity
import com.example.data.model.UnitWithResidents
import com.example.data.model.VisitorLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BuildingDao : ResidentDao, VisitorLogDao, RepairOrderDao, TechnicianDao, ManagerDao, ScheduledServiceDao, ServiceOfferDao {

    // --- Building Config (Configuration & Active QR Metadata) ---
    @Query("SELECT * FROM building_config WHERE id = :id LIMIT 1")
    fun getBuildingConfigFlow(id: String = "primary_building"): Flow<BuildingConfigEntity?>

    @Query("SELECT * FROM building_config LIMIT 1")
    fun getPrimaryBuildingConfigFlow(): Flow<BuildingConfigEntity?>

    @Query("SELECT * FROM building_config WHERE id = :id LIMIT 1")
    suspend fun getBuildingConfig(id: String = "primary_building"): BuildingConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateBuildingConfig(config: BuildingConfigEntity)

    @Query("UPDATE building_config SET activeQrPayload = :payload, qrGeneratedAt = :generatedAt, qrExpiresAt = :expiresAt, qrRelayToken = :token, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateActiveQrMetadata(
        id: String = "primary_building",
        payload: String?,
        generatedAt: Long,
        expiresAt: Long,
        token: String,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE building_config SET isManagerOnline = :isOnline, lastSyncTimestamp = :timestamp, updatedAt = :timestamp WHERE id = :id")
    suspend fun updateManagerOnlineStatus(
        id: String = "primary_building",
        isOnline: Boolean,
        timestamp: Long = System.currentTimeMillis()
    )

    // --- Building ---
    @Query("SELECT * FROM buildings LIMIT 1")
    fun getPrimaryBuildingFlow(): Flow<BuildingEntity?>

    @Query("SELECT * FROM buildings LIMIT 1")
    suspend fun getPrimaryBuilding(): BuildingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateBuilding(building: BuildingEntity)

    // --- Relational Building / Unit / Resident / Manager Queries ---
    @Transaction
    @Query("SELECT * FROM buildings LIMIT 1")
    fun getPrimaryBuildingWithDetailsFlow(): Flow<BuildingWithDetails?>

    @Transaction
    @Query("SELECT * FROM buildings WHERE id = :buildingId LIMIT 1")
    fun getBuildingWithDetailsFlow(buildingId: String): Flow<BuildingWithDetails?>

    @Transaction
    @Query("SELECT * FROM buildings WHERE id = :buildingId LIMIT 1")
    suspend fun getBuildingWithDetails(buildingId: String): BuildingWithDetails?

    @Transaction
    @Query("SELECT * FROM units WHERE buildingId = :buildingId ORDER BY unitNumber ASC")
    fun getUnitsWithResidentsFlow(buildingId: String): Flow<List<UnitWithResidents>>

    @Transaction
    @Query("SELECT * FROM units WHERE id = :unitId LIMIT 1")
    fun getUnitWithResidentsFlow(unitId: String): Flow<UnitWithResidents?>

    @Transaction
    @Query("SELECT * FROM units WHERE id = :unitId LIMIT 1")
    suspend fun getUnitWithResidents(unitId: String): UnitWithResidents?

    // --- Charge Rules ---
    @Query("SELECT * FROM charge_rules LIMIT 1")
    fun getPrimaryChargeRuleFlow(): Flow<ChargeRuleEntity?>

    @Query("SELECT * FROM charge_rules WHERE buildingId = :buildingId LIMIT 1")
    suspend fun getChargeRuleForBuilding(buildingId: String): ChargeRuleEntity?

    @Query("SELECT * FROM charge_rules")
    suspend fun getAllChargeRules(): List<ChargeRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateChargeRule(rule: ChargeRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChargeRules(rules: List<ChargeRuleEntity>)

    // --- Financial Periods ---
    @Query("SELECT * FROM financial_periods ORDER BY startDate DESC")
    fun getAllFinancialPeriodsFlow(): Flow<List<FinancialPeriodEntity>>

    @Query("SELECT * FROM financial_periods ORDER BY startDate DESC")
    suspend fun getAllFinancialPeriods(): List<FinancialPeriodEntity>

    @Query("SELECT * FROM financial_periods WHERE status = 'Open' LIMIT 1")
    fun getCurrentOpenFinancialPeriodFlow(): Flow<FinancialPeriodEntity?>

    @Query("SELECT * FROM financial_periods ORDER BY startDate DESC LIMIT 1")
    suspend fun getLatestFinancialPeriod(): FinancialPeriodEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFinancialPeriod(period: FinancialPeriodEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFinancialPeriods(periods: List<FinancialPeriodEntity>)

    @Update
    suspend fun updateFinancialPeriod(period: FinancialPeriodEntity)

    // --- Units ---
    @Query("SELECT * FROM units ORDER BY unitNumber ASC")
    fun getAllUnitsFlow(): Flow<List<UnitEntity>>

    @Query("SELECT * FROM units ORDER BY unitNumber ASC")
    suspend fun getAllUnits(): List<UnitEntity>

    @Query("SELECT * FROM units WHERE id = :unitId LIMIT 1")
    suspend fun getUnitById(unitId: String): UnitEntity?

    @Query("SELECT * FROM units WHERE unitNumber = :unitNumber LIMIT 1")
    suspend fun getUnitByNumber(unitNumber: Int): UnitEntity?

    @Query("SELECT * FROM units WHERE UPPER(membershipStatus) = 'PENDING'")
    fun getPendingUnitsFlow(): Flow<List<UnitEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUnit(unit: UnitEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUnits(units: List<UnitEntity>)

    @Update
    suspend fun updateUnit(unit: UnitEntity)

    @Query("DELETE FROM units WHERE id = :unitId")
    suspend fun deleteUnit(unitId: String)

    @Query("UPDATE units SET membershipStatus = :status, updatedAt = :updatedAt, syncStatus = 'PENDING_SYNC' WHERE id = :unitId")
    suspend fun updateUnitMembershipStatus(unitId: String, status: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE units SET currentDebt = currentDebt + :amount, updatedAt = :updatedAt, syncStatus = 'PENDING_SYNC' WHERE id = :unitId")
    suspend fun adjustUnitDebt(unitId: String, amount: Long, updatedAt: Long = System.currentTimeMillis())

    // --- Expenses ---
    @Query("SELECT * FROM expenses ORDER BY createdTimestamp DESC")
    fun getAllExpensesFlow(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses ORDER BY createdTimestamp DESC")
    suspend fun getAllExpenses(): List<ExpenseEntity>

    @Query("SELECT * FROM expenses WHERE isPublicToResidents = 1 ORDER BY createdTimestamp DESC")
    fun getPublicExpensesFlow(): Flow<List<ExpenseEntity>>

    @Query("SELECT SUM(amount) FROM expenses")
    fun getTotalExpensesSumFlow(): Flow<Long?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: ExpenseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpenses(expenses: List<ExpenseEntity>)

    @Query("DELETE FROM expenses WHERE id = :expenseId")
    suspend fun deleteExpense(expenseId: String)

    // --- Payments ---
    @Query("SELECT * FROM payment_receipts ORDER BY createdTimestamp DESC")
    fun getAllPaymentsFlow(): Flow<List<PaymentReceiptEntity>>

    @Query("SELECT * FROM payment_receipts ORDER BY createdTimestamp DESC")
    suspend fun getAllPayments(): List<PaymentReceiptEntity>

    @Query("SELECT * FROM payment_receipts WHERE unitId = :unitId ORDER BY createdTimestamp DESC")
    fun getPaymentsByUnitFlow(unitId: String): Flow<List<PaymentReceiptEntity>>

    @Query("SELECT * FROM payment_receipts WHERE UPPER(status) LIKE '%PENDING%' ORDER BY createdTimestamp DESC")
    fun getPendingPaymentsFlow(): Flow<List<PaymentReceiptEntity>>

    @Query("SELECT SUM(amount) FROM payment_receipts WHERE UPPER(status) LIKE '%APPROV%'")
    fun getTotalApprovedPaymentsSumFlow(): Flow<Long?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: PaymentReceiptEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayments(payments: List<PaymentReceiptEntity>)

    @Update
    suspend fun updatePayment(payment: PaymentReceiptEntity)

    @Transaction
    suspend fun approvePaymentReceipt(paymentId: String, managerNote: String? = null) {
        val payment = getPaymentById(paymentId) ?: return
        if (payment.status.equals("APPROVED", ignoreCase = true)) return
        
        // Mark payment approved
        val cleanNote = managerNote?.trim()?.takeIf { it.isNotBlank() }
        updatePaymentStatus(paymentId, "Approved", cleanNote)
        
        // Subtract paid amount from unit debt (credit the unit)
        adjustUnitDebt(payment.unitId, -payment.amount)
        
        // Log audit event
        insertAuditLog(
            AuditLogEntity(
                buildingId = payment.buildingId,
                actionType = "PAYMENT_APPROVED",
                description = "تأیید فیش واریزی به مبلغ ${payment.amount} تومان برای واحد ${payment.unitNumber} (کد پیگیری: ${payment.trackingNumber})",
                performedBy = "مدیر ساختمان",
                details = cleanNote ?: "شناسه تراکنش: ${payment.id}"
            )
        )
    }

    @Query("SELECT * FROM payment_receipts WHERE id = :id LIMIT 1")
    suspend fun getPaymentById(id: String): PaymentReceiptEntity?

    @Query("UPDATE payment_receipts SET status = :status, managerNote = :reason, rejectionReason = :reason, updatedAt = :updatedAt, syncStatus = 'PENDING_SYNC' WHERE id = :id")
    suspend fun updatePaymentStatus(id: String, status: String, reason: String?, updatedAt: Long = System.currentTimeMillis())

    // --- Maintenance Tickets ---
    @Query("SELECT * FROM maintenance_tickets ORDER BY CASE UPPER(priority) WHEN 'EMERGENCY' THEN 1 WHEN 'HIGH' THEN 2 ELSE 3 END, supporterCount DESC, createdTimestamp DESC, createdDate DESC")
    fun getAllTicketsFlow(): Flow<List<MaintenanceTicketEntity>>

    @Query("SELECT * FROM maintenance_tickets ORDER BY createdDate DESC")
    suspend fun getAllTickets(): List<MaintenanceTicketEntity>

    @Query("SELECT * FROM maintenance_tickets WHERE id = :id LIMIT 1")
    suspend fun getTicketById(id: String): MaintenanceTicketEntity?

    @Query("SELECT * FROM maintenance_tickets WHERE unitId = :unitId ORDER BY createdDate DESC")
    fun getTicketsByUnitFlow(unitId: String): Flow<List<MaintenanceTicketEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTicket(ticket: MaintenanceTicketEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTickets(tickets: List<MaintenanceTicketEntity>)

    @Query("UPDATE maintenance_tickets SET status = :status, managerResponse = :response, resolvedDate = :resolvedDate, updatedAt = :updatedAt, syncStatus = 'PENDING_SYNC' WHERE id = :id")
    suspend fun updateTicketStatus(id: String, status: String, response: String, resolvedDate: String?, updatedAt: Long = System.currentTimeMillis())

    // --- Announcements ---
    @Query("SELECT * FROM announcements ORDER BY createdTimestamp DESC")
    fun getAllAnnouncementsFlow(): Flow<List<AnnouncementEntity>>

    @Query("SELECT * FROM announcements ORDER BY createdTimestamp DESC")
    suspend fun getAllAnnouncements(): List<AnnouncementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnnouncement(announcement: AnnouncementEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnnouncements(announcements: List<AnnouncementEntity>)

    @Query("DELETE FROM announcements WHERE id = :id")
    suspend fun deleteAnnouncement(id: String)

    // --- Audit Logs ---
    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC LIMIT 100")
    fun getAuditLogsFlow(): Flow<List<AuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AuditLogEntity)

    // --- Repair Order Financial Settlement Transaction ---
    @Transaction
    suspend fun settleRepairOrderToExpenseTransaction(
        orderId: String,
        expense: ExpenseEntity,
        now: Long = System.currentTimeMillis()
    ): Boolean {
        val existing = getRepairOrderById(orderId) ?: return false
        if (existing.isPaidFromFund || existing.expenseId != null || existing.status == RepairOrderStatus.PAID) {
            return false
        }
        val effectiveCost = if (existing.finalCost > 0L) existing.finalCost else expense.amount
        insertExpense(expense.copy(amount = effectiveCost))
        insertRepairOrder(
            existing.copy(
                status = RepairOrderStatus.PAID,
                finalCost = effectiveCost,
                expenseId = expense.id,
                isPaidFromFund = true,
                updatedTimestamp = now,
                completedTimestamp = existing.completedTimestamp ?: now
            )
        )
        insertAuditLog(
            AuditLogEntity(
                buildingId = existing.buildingId,
                actionType = "REPAIR_ORDER_SETTLED",
                description = "تسویه سفارش تعمیر ${existing.orderCode} («${existing.title}») به مبلغ $effectiveCost تومان و ثبت در هزینه‌های صندوق",
                performedBy = "مدیر ساختمان",
                details = "سفارش: ${existing.id} | سند هزینه: ${expense.id}"
            )
        )
        return true
    }

    // --- Atomic Snapp-style Technician Order Claim Transaction ---
    @Transaction
    suspend fun claimRepairOrderByTechnicianTransaction(
        offerId: String,
        orderId: String,
        technician: TechnicianEntity,
        scheduledDate: String,
        now: Long = System.currentTimeMillis()
    ): Boolean {
        val existing = getRepairOrderById(orderId) ?: return false
        if (existing.status in setOf(
                RepairOrderStatus.COMPLETED,
                RepairOrderStatus.PAID,
                RepairOrderStatus.CANCELLED
            )
        ) {
            return false
        }
        val canClaim = existing.status in setOf(
            RepairOrderStatus.REQUESTED,
            RepairOrderStatus.QUOTED,
            RepairOrderStatus.APPROVED
        ) || (existing.technicianId.isBlank() && existing.technicianName.isBlank())
        if (!canClaim) return false

        val resolvedSchedule = scheduledDate.trim().ifBlank { existing.preferredTimeSlot }
        insertRepairOrder(
            existing.copy(
                status = RepairOrderStatus.DISPATCHED,
                technicianId = technician.id,
                technicianName = technician.fullName,
                technicianPhone = technician.phoneNumber,
                vendorCompany = technician.companyName.ifBlank { existing.vendorCompany },
                scheduledDate = resolvedSchedule,
                updatedTimestamp = now
            )
        )
        updateTechnicianNotificationStatus(offerId, TechnicianOfferStatus.ACCEPTED, now)
        expireCompetingOffersForOrder(orderId, offerId, now)
        insertAuditLog(
            AuditLogEntity(
                buildingId = existing.buildingId,
                actionType = "TECHNICIAN_CLAIMED_ORDER",
                description = "سفارش تعمیر ${existing.orderCode} توسط متخصص «${technician.fullName}» پذیرفته شد و در حالت اعزام قرار گرفت.",
                performedBy = technician.fullName,
                details = "زمان مراجعه: $resolvedSchedule | شماره تماس: ${technician.phoneNumber}"
            )
        )
        return true
    }
}
