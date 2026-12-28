package com.example

import android.app.Application
import com.example.data.database.AppDatabase
import com.example.data.repository.AccountingEnhancementsStore
import com.example.data.repository.AnnouncementExtrasStore
import com.example.data.repository.BuildingOperationsStore
import com.example.data.repository.BuildingRepository
import com.example.data.repository.CommunityHubStore
import com.example.data.repository.MaintenanceEnhancementsStore
import com.example.data.repository.OrderChatStore
import com.example.data.repository.OverdueReminderStore
import com.example.data.security.AuthPreferences
import com.example.data.security.BuildingFinancePolicyStore
import com.example.data.security.DataGovernancePolicyStore
import com.example.data.sync.StoreAndForwardRelay
import com.example.util.AnnouncementCheckJobService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class ParmisApplication : Application() {
    val applicationScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val authPreferences: AuthPreferences by lazy {
        AuthPreferences(this)
    }

    val financePolicyStore: BuildingFinancePolicyStore by lazy {
        BuildingFinancePolicyStore(this)
    }

    val dataGovernanceStore: DataGovernancePolicyStore by lazy {
        DataGovernancePolicyStore(this)
    }

    val orderChatStore: OrderChatStore by lazy {
        OrderChatStore(this)
    }

    val communityHubStore: CommunityHubStore by lazy {
        CommunityHubStore(this)
    }

    val accountingStore: AccountingEnhancementsStore by lazy {
        AccountingEnhancementsStore(this)
    }

    val operationsStore: BuildingOperationsStore by lazy {
        BuildingOperationsStore(this)
    }

    val announcementExtrasStore: AnnouncementExtrasStore by lazy {
        AnnouncementExtrasStore(this)
    }

    val overdueReminderStore: OverdueReminderStore by lazy {
        OverdueReminderStore(this)
    }

    val maintenanceEnhancementsStore: MaintenanceEnhancementsStore by lazy {
        MaintenanceEnhancementsStore(this)
    }

    val database: AppDatabase by lazy {
        AppDatabase.getDatabase(this, applicationScope)
    }

    val relay: StoreAndForwardRelay by lazy {
        StoreAndForwardRelay()
    }

    val repository: BuildingRepository by lazy {
        BuildingRepository(
            dao = database.buildingDao(),
            relay = relay,
            authPreferences = authPreferences,
            repositoryScope = applicationScope
        )
    }

    override fun onCreate() {
        super.onCreate()
        runCatching {
            AnnouncementCheckJobService.schedulePeriodicCheck(this)
        }
    }
}
