package com.example.ui.viewmodel

import com.example.data.model.RepairOrderEntity
import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.TechnicianEntity
import com.example.data.model.UnitEntity
import com.example.data.model.VisitorLogEntity

enum class PresenceMapMode {
    GPS_RADAR,
    BUILDING_PLAN
}

enum class PresenceFilter {
    ALL,
    PEOPLE_INSIDE,
    TECHNICIANS,
    ACTIVE_DISPATCH,
    ACTIVE_HOMES,
    DISCOUNT_OFFERS
}

enum class PresencePinCategory {
    BUILDING_ANCHOR,
    MY_GPS,
    VISITOR_INSIDE,
    TECH_DISPATCHED,
    TECH_ONLINE,
    TECH_OFFLINE,
    ACTIVE_SERVICE_HOME
}

data class PresencePin(
    val id: String,
    val title: String,
    val subtitle: String,
    val badgeText: String,
    val category: PresencePinCategory,
    val floorNumber: Int?,
    val unitNumber: Int?,
    val zoneLabel: String,
    val latitude: Double?,
    val longitude: Double?,
    val distanceMeters: Double?,
    val etaMinutes: Int?,
    val phone: String = "",
    val statusLabel: String = "",
    val linkedOrderCode: String? = null,
    val linkedOrderId: String? = null,
    val linkedVisitorLogId: String? = null,
    val linkedTechnicianId: String? = null,
    val isActivePresence: Boolean = true,
    val linkedOfferIds: List<String> = emptyList(),
    val bestDiscountPercent: Int = 0,
    val locationUpdatedAt: Long = 0L,
    val activeServiceSummary: String = "",
    val neededCategoriesCsv: String = ""
)

data class UnitPresenceItem(
    val unit: UnitEntity,
    val insideVisitors: List<VisitorLogEntity>,
    val activeOrders: List<RepairOrderEntity>,
    val assignedTechs: List<TechnicianEntity>,
    val openTickets: List<MaintenanceTicketEntity> = emptyList(),
    val activeRequestCount: Int = 0
)

data class FloorPresenceSummary(
    val floorNumber: Int,
    val units: List<UnitPresenceItem>,
    val visitorsCount: Int,
    val activeTechsCount: Int,
    val activeHomesCount: Int = 0
)

data class CommonZonePresence(
    val zoneId: String,
    val title: String,
    val subtitle: String,
    val visitors: List<VisitorLogEntity>,
    val activeOrders: List<RepairOrderEntity>,
    val technicians: List<TechnicianEntity>
)

data class PresenceMapSnapshot(
    val buildingName: String,
    val buildingAddress: String,
    val buildingLat: Double,
    val buildingLng: Double,
    val pins: List<PresencePin>,
    val floors: List<FloorPresenceSummary>,
    val commonZones: List<CommonZonePresence>,
    val insideVisitorsCount: Int,
    val totalResidentsCount: Int,
    val onlineTechsCount: Int,
    val dispatchedTechsCount: Int,
    val activeServiceHomesCount: Int = 0,
    val activeOffersCount: Int = 0
)
