package com.example.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.RepairOrderEntity
import com.example.data.model.ServiceOfferEntity
import com.example.data.model.TechnicianEntity
import com.example.ui.components.AppModalDialogsState
import com.example.ui.components.ServiceOfferBookingDialog
import com.example.ui.screens.PresenceMapScreen
import com.example.ui.viewmodel.BuildingViewModel
import com.example.ui.viewmodel.ManagerTab
import com.example.ui.viewmodel.PresenceMapSnapshot
import com.example.ui.viewmodel.UserRole
import com.example.util.DeviceGeoPoint

@Composable
fun PresenceMapRoute(
    viewModel: BuildingViewModel,
    presenceMapSnapshot: PresenceMapSnapshot,
    currentRole: UserRole,
    currentTechnician: TechnicianEntity?,
    deviceLocation: DeviceGeoPoint?,
    repairOrders: List<RepairOrderEntity>,
    dialogState: AppModalDialogsState,
    onDialogStateChange: (AppModalDialogsState) -> Unit,
    debtSplits: Map<String, com.example.data.repository.UnitDebtSplit> = emptyMap(),
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val serviceOffers by viewModel.serviceOffers.collectAsStateWithLifecycle()
    val isLiveGpsSharingEnabled by viewModel.isLiveGpsSharingEnabled.collectAsStateWithLifecycle()
    val isMissionOnlyGpsEnabled by viewModel.isMissionOnlyGpsEnabled.collectAsStateWithLifecycle()
    val preferredMapLayer by viewModel.preferredMapLayer.collectAsStateWithLifecycle()
    val units by viewModel.units.collectAsStateWithLifecycle()
    val currentResidentUnit by viewModel.currentResidentUnit.collectAsStateWithLifecycle()
    var bookingOffer by remember { mutableStateOf<ServiceOfferEntity?>(null) }

    BackHandler(onBack = onBack)

    PresenceMapScreen(
        snapshot = presenceMapSnapshot,
        currentRole = currentRole,
        currentTechnician = currentTechnician,
        deviceLocation = deviceLocation,
        onBack = onBack,
        onRefreshGpsLocation = { pinTech -> viewModel.refreshDeviceLocation(context, pinTech) },
        onLiveDeviceLocation = { point -> viewModel.updateLiveDeviceLocation(point) },
        onUpdateTechnicianZone = { techId, zone -> viewModel.updateTechnicianZone(techId, zone) },
        onRecordVisitorExit = { logId -> viewModel.recordVisitorExit(logId) },
        onOpenOrderById = { orderId ->
            val targetOrder = repairOrders.find { it.id == orderId }
            onBack()
            if (targetOrder != null) {
                if (currentRole == UserRole.MANAGER) {
                    viewModel.selectManagerTab(ManagerTab.TICKETS)
                    onDialogStateChange(dialogState.copy(activeManagerRepairOrder = targetOrder))
                } else if (currentRole == UserRole.RESIDENT) {
                    onDialogStateChange(dialogState.copy(activeResidentRepairOrder = targetOrder))
                }
            }
        },
        serviceOffers = serviceOffers,
        isLiveGpsSharingEnabled = isLiveGpsSharingEnabled,
        onToggleLiveGpsSharing = { viewModel.toggleLiveGpsSharing(it) },
        isMissionOnlyGpsEnabled = isMissionOnlyGpsEnabled,
        onToggleMissionOnlyGps = { viewModel.toggleMissionOnlyGps(it) },
        initialTileLayerName = preferredMapLayer,
        onTileLayerChanged = { viewModel.setPreferredMapLayer(it) },
        onBookOfferClick = { bookingOffer = it },
        onSaveBuildingLocation = if (currentRole == UserRole.MANAGER) {
            { lat, lng -> viewModel.updateBuildingGpsLocation(lat, lng) }
        } else null,
        formatCurrency = { viewModel.formatCurrency(it) },
        debtSplits = debtSplits
    )

    bookingOffer?.let { offer ->
        ServiceOfferBookingDialog(
            offer = offer,
            units = units,
            currentUnit = currentResidentUnit,
            isManager = currentRole == UserRole.MANAGER,
            formatCurrency = { viewModel.formatCurrency(it) },
            onDismiss = { bookingOffer = null },
            onConfirmBook = { unit, slot, note ->
                viewModel.bookServiceOffer(offer, unit, slot, note) {
                    bookingOffer = null
                }
            }
        )
    }
}
