package com.example.ui.viewmodel

import com.example.data.model.BuildingEntity
import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderScope
import com.example.data.model.RepairOrderStatus
import com.example.data.model.RepairServiceCategory
import com.example.data.model.ScheduledServiceEntity
import com.example.data.model.ServiceOfferEntity
import com.example.data.model.TechnicianEntity
import com.example.data.model.UnitEntity
import com.example.data.model.VisitorLogEntity
import com.example.util.DeviceGeoPoint
import com.example.util.DeviceLocationTracker

object PresenceMapStateBuilder {

    const val DEFAULT_LAT = 35.7575
    const val DEFAULT_LNG = 51.4380

    private val CLOSED_ORDER_STATUSES = setOf(
        RepairOrderStatus.COMPLETED,
        RepairOrderStatus.PAID,
        RepairOrderStatus.CANCELLED
    )
    private val CLOSED_TICKET_STATUSES = setOf("RESOLVED", "REJECTED", "CLOSED")

    fun buildSnapshot(
        building: BuildingEntity?,
        units: List<UnitEntity>,
        activeInsideVisitors: List<VisitorLogEntity>,
        technicians: List<TechnicianEntity>,
        repairOrders: List<RepairOrderEntity>,
        deviceLocation: DeviceGeoPoint?,
        tickets: List<MaintenanceTicketEntity> = emptyList(),
        scheduledServices: List<ScheduledServiceEntity> = emptyList(),
        serviceOffers: List<ServiceOfferEntity> = emptyList(),
        now: Long = System.currentTimeMillis()
    ): PresenceMapSnapshot {
        val bLat = building?.latitude ?: DEFAULT_LAT
        val bLng = building?.longitude ?: DEFAULT_LNG
        val bName = building?.name?.ifBlank { "ساختمان ثبت‌نشده" } ?: "ساختمان ثبت‌نشده"
        val bAddr = building?.address.orEmpty()

        val activeDispatchOrders = repairOrders.filter {
            it.status in setOf(RepairOrderStatus.DISPATCHED, RepairOrderStatus.IN_PROGRESS)
        }
        val openRepairOrders = repairOrders.filter { it.status !in CLOSED_ORDER_STATUSES }
        val openTickets = tickets.filter { it.status.trim().uppercase() !in CLOSED_TICKET_STATUSES }
        val dueScheduled = scheduledServices.filter { it.isActive && it.nextDueTimestamp <= now && it.activeOrderId == null }
        val availableOffers = serviceOffers.filter { it.isAvailable(now) }
        val offersByTechId = availableOffers.groupBy { it.technicianId }

        val activeOrdersByTechId = mutableMapOf<String, RepairOrderEntity>()
        technicians.forEach { tech ->
            val matched = activeDispatchOrders.firstOrNull { order ->
                com.example.util.TechnicianEarningsAnalytics.matchesTechnician(tech, order)
            }
            if (matched != null) activeOrdersByTechId[tech.id] = matched
        }

        val unitByNumber = units.associateBy { it.unitNumber }
        val pins = mutableListOf<PresencePin>()

        pins.add(
            PresencePin(
                id = "building-anchor",
                title = bName,
                subtitle = bAddr.ifBlank { "پس از ثبت اطلاعات ساختمان، نشانی و طبقات نمایش داده می‌شود" },
                badgeText = "ساختمان",
                category = PresencePinCategory.BUILDING_ANCHOR,
                floorNumber = null,
                unitNumber = null,
                zoneLabel = "پلاک ساختمان",
                latitude = bLat,
                longitude = bLng,
                distanceMeters = 0.0,
                etaMinutes = 0,
                phone = building?.managerPhone.orEmpty(),
                statusLabel = "${units.size} واحد • ${building?.totalFloors ?: 0} طبقه"
            )
        )

        if (deviceLocation != null) {
            val dist = DeviceLocationTracker.haversineDistanceMeters(
                deviceLocation.latitude, deviceLocation.longitude, bLat, bLng
            )
            val providerName = DeviceLocationTracker.providerLabelPersian(deviceLocation.provider)
            val fixTime = DeviceLocationTracker.formatFixTimePersian(deviceLocation.timestamp)
            val accuracyText = if (deviceLocation.accuracyMeters > 0f) {
                "دقت ±${deviceLocation.accuracyMeters.toInt()} متر"
            } else {
                "دقت نامشخص"
            }
            pins.add(
                PresencePin(
                    id = "my-device-gps",
                    title = "موقعیت فعلی شما (GPS)",
                    subtitle = "$accuracyText • $providerName",
                    badgeText = if (deviceLocation.isLiveFix) "زنده" else "شما",
                    category = PresencePinCategory.MY_GPS,
                    floorNumber = null,
                    unitNumber = null,
                    zoneLabel = DeviceLocationTracker.formatDistancePersian(dist),
                    latitude = deviceLocation.latitude,
                    longitude = deviceLocation.longitude,
                    distanceMeters = dist,
                    etaMinutes = DeviceLocationTracker.estimateEtaMinutes(dist),
                    statusLabel = "${if (deviceLocation.isLiveFix) "دریافت زنده" else "آخرین مختصات دستگاه"} • ساعت $fixTime",
                    locationUpdatedAt = deviceLocation.timestamp
                )
            )
        }

        activeInsideVisitors.forEachIndexed { index, visitor ->
            val unit = unitByNumber[visitor.unitNumber]
            val floor = unit?.floorNumber ?: ((visitor.unitNumber + 1) / 2).coerceAtLeast(1)
            val angle = (index + 1) * 1.15
            pins.add(
                PresencePin(
                    id = "visitor-${visitor.id}",
                    title = visitor.visitorName,
                    subtitle = "${visitor.getPurposePersian()} • واحد ${visitor.unitNumber} (طبقه $floor)",
                    badgeText = if (visitor.visitPurpose.equals("SERVICE", true)) "خدماتی داخل" else "حاضر داخل",
                    category = PresencePinCategory.VISITOR_INSIDE,
                    floorNumber = floor,
                    unitNumber = visitor.unitNumber,
                    zoneLabel = inferVisitorZone(visitor, floor),
                    latitude = bLat + 0.00022 * kotlin.math.sin(angle),
                    longitude = bLng + 0.00026 * kotlin.math.cos(angle),
                    distanceMeters = 0.0,
                    etaMinutes = 0,
                    phone = visitor.visitorPhone,
                    statusLabel = "حاضر در ساختمان • میزبان: ${visitor.hostResidentName}",
                    linkedVisitorLogId = visitor.id,
                    isActivePresence = true
                )
            )
        }

        technicians.forEachIndexed { index, tech ->
            val activeOrder = activeOrdersByTechId[tech.id]
            val techOffers = offersByTechId[tech.id].orEmpty()
            val bestDiscount = techOffers.maxOfOrNull { it.discountPercent } ?: 0
            val pinCategory = when {
                activeOrder != null -> PresencePinCategory.TECH_DISPATCHED
                tech.isOnline -> PresencePinCategory.TECH_ONLINE
                else -> PresencePinCategory.TECH_OFFLINE
            }
            val fallbackLat = ((index % 3) - 1) * 0.0014 + 0.0008
            val fallbackLng = (((index + 1) % 3) - 1) * 0.0016 - 0.0006
            val tLat = tech.latitude ?: if (activeOrder != null) bLat + 0.00018 else bLat + fallbackLat
            val tLng = tech.longitude ?: if (activeOrder != null) bLng - 0.00018 else bLng + fallbackLng
            val dist = DeviceLocationTracker.haversineDistanceMeters(tLat, tLng, bLat, bLng)

            val targetUnit = activeOrder?.unitNumber?.let { unitByNumber[it] }
            val floor = if (activeOrder != null) {
                if (activeOrder.scope == RepairOrderScope.COMMON_AREA) 0 else targetUnit?.floorNumber
            } else null

            val zoneText = when {
                activeOrder != null && activeOrder.scope == RepairOrderScope.COMMON_AREA ->
                    inferCommonZoneForCategory(activeOrder.serviceCategory)
                activeOrder != null -> "واحد ${activeOrder.unitNumber} (طبقه ${floor ?: 1})"
                tech.currentZone.isNotBlank() -> tech.currentZone
                else -> DeviceLocationTracker.formatDistancePersian(dist)
            }
            val gpsRecency = if (tech.locationUpdatedAt > 0L) {
                val isRecentLive = (now - tech.locationUpdatedAt) <= 120_000L
                val timeLabel = DeviceLocationTracker.formatFixTimePersian(tech.locationUpdatedAt)
                if (isRecentLive) "بروزرسانی زنده • ساعت $timeLabel" else "آخرین موقعیت • ساعت $timeLabel"
            } else ""

            val baseStatus = when {
                activeOrder != null -> "${RepairOrderStatus.persianLabel(activeOrder.status)} • سفارش ${activeOrder.orderCode}"
                tech.isOnline -> "آنلاین • آماده اعزام فوری"
                else -> "آفلاین"
            }
            val fullStatus = listOf(baseStatus, gpsRecency).filter { it.isNotBlank() }.joinToString(" | ")
            val badgeText = when {
                bestDiscount > 0 -> "${bestDiscount}% تخفیف"
                activeOrder != null -> "اعزام فعال"
                tech.isOnline -> "آنلاین زنده"
                else -> "آفلاین"
            }

            pins.add(
                PresencePin(
                    id = "tech-${tech.id}",
                    title = tech.fullName,
                    subtitle = buildString {
                        append(tech.specialtiesPersianLabel())
                        if (techOffers.isNotEmpty()) append(" • ${techOffers.size} آگهی تخفیف")
                    },
                    badgeText = badgeText,
                    category = pinCategory,
                    floorNumber = floor,
                    unitNumber = activeOrder?.unitNumber,
                    zoneLabel = zoneText,
                    latitude = tLat,
                    longitude = tLng,
                    distanceMeters = dist,
                    etaMinutes = DeviceLocationTracker.estimateEtaMinutes(dist),
                    phone = tech.phoneNumber,
                    statusLabel = fullStatus,
                    linkedOrderCode = activeOrder?.orderCode,
                    linkedOrderId = activeOrder?.id,
                    linkedTechnicianId = tech.id,
                    isActivePresence = activeOrder != null || tech.isOnline,
                    linkedOfferIds = techOffers.map { it.id },
                    bestDiscountPercent = bestDiscount,
                    locationUpdatedAt = tech.locationUpdatedAt
                )
            )
        }

        val unitOrdersByNum = openRepairOrders
            .filter { it.scope == RepairOrderScope.PRIVATE_UNIT }
            .groupBy { it.unitNumber }
        val unitTicketsByNum = openTickets.groupBy { it.unitNumber }
        val activeUnitNumbers = (unitOrdersByNum.keys + unitTicketsByNum.keys).sorted()
        var activeHomesCount = 0

        activeUnitNumbers.forEachIndexed { idx, unitNum ->
            val uOrders = unitOrdersByNum[unitNum].orEmpty()
            val uTickets = unitTicketsByNum[unitNum].orEmpty()
            val totalReq = uOrders.size + uTickets.size
            if (totalReq == 0) return@forEachIndexed
            activeHomesCount++
            val unit = unitByNumber[unitNum]
            val floor = unit?.floorNumber ?: ((unitNum + 1) / 2).coerceAtLeast(1)
            val cats = (uOrders.map { it.serviceCategory } +
                uTickets.map { RepairServiceCategory.fromTicketCategory(it.category) }).distinct()
            val catsLabel = cats.joinToString(" • ") { RepairServiceCategory.persianLabel(it) }
            val angle = (idx + 1) * 1.45 + 0.6
            val hLat = bLat + 0.00034 * kotlin.math.sin(angle)
            val hLng = bLng + 0.00038 * kotlin.math.cos(angle)
            val dist = deviceLocation?.let {
                DeviceLocationTracker.haversineDistanceMeters(it.latitude, it.longitude, hLat, hLng)
            } ?: 0.0
            val headline = uOrders.firstOrNull()?.title ?: uTickets.firstOrNull()?.title ?: "نیاز به سرویس"

            pins.add(
                PresencePin(
                    id = "active-home-unit-$unitNum",
                    title = "واحد $unitNum (${unit?.residentName?.ifBlank { "نیازمند خدمات" } ?: "نیازمند خدمات"})",
                    subtitle = "$catsLabel • $headline",
                    badgeText = "$totalReq درخواست فعال",
                    category = PresencePinCategory.ACTIVE_SERVICE_HOME,
                    floorNumber = floor,
                    unitNumber = unitNum,
                    zoneLabel = "طبقه $floor • واحد $unitNum",
                    latitude = hLat,
                    longitude = hLng,
                    distanceMeters = dist,
                    etaMinutes = DeviceLocationTracker.estimateEtaMinutes(dist),
                    phone = unit?.residentPhone?.ifBlank { building?.managerPhone.orEmpty() } ?: building?.managerPhone.orEmpty(),
                    statusLabel = "خانه فعال جهت سرویس • $totalReq مورد باز در انتظار رسیدگی",
                    linkedOrderCode = uOrders.firstOrNull()?.orderCode,
                    linkedOrderId = uOrders.firstOrNull()?.id,
                    isActivePresence = true,
                    activeServiceSummary = buildList {
                        uOrders.forEach { add("${it.orderCode}: ${it.title}") }
                        uTickets.forEach { add("تیکت: ${it.title}") }
                    }.joinToString(" | "),
                    neededCategoriesCsv = cats.joinToString(",")
                )
            )
        }

        val commonOpenOrders = openRepairOrders.filter { it.scope == RepairOrderScope.COMMON_AREA }
        val commonActiveTotal = commonOpenOrders.size + dueScheduled.size
        if (commonActiveTotal > 0) {
            activeHomesCount++
            val commonCats = (commonOpenOrders.map { it.serviceCategory } + dueScheduled.map { it.serviceCategory }).distinct()
            val cLat = bLat + 0.00016
            val cLng = bLng + 0.00016
            val dist = deviceLocation?.let {
                DeviceLocationTracker.haversineDistanceMeters(it.latitude, it.longitude, cLat, cLng)
            } ?: 0.0
            pins.add(
                PresencePin(
                    id = "active-home-common",
                    title = "$bName • مشاعات فعال",
                    subtitle = commonCats.joinToString(" • ") { RepairServiceCategory.persianLabel(it) },
                    badgeText = "$commonActiveTotal نیاز خدماتی",
                    category = PresencePinCategory.ACTIVE_SERVICE_HOME,
                    floorNumber = 0,
                    unitNumber = null,
                    zoneLabel = "مشاعات و تأسیسات مرکزی",
                    latitude = cLat,
                    longitude = cLng,
                    distanceMeters = dist,
                    etaMinutes = DeviceLocationTracker.estimateEtaMinutes(dist),
                    phone = building?.managerPhone.orEmpty(),
                    statusLabel = "${commonOpenOrders.size} سفارش مشاعات • ${dueScheduled.size} سرویس دوره‌ای سررسیدشده",
                    linkedOrderCode = commonOpenOrders.firstOrNull()?.orderCode,
                    linkedOrderId = commonOpenOrders.firstOrNull()?.id,
                    isActivePresence = true,
                    activeServiceSummary = buildList {
                        commonOpenOrders.forEach { add("${it.orderCode}: ${it.title}") }
                        dueScheduled.forEach { add("دوره‌ای: ${it.title}") }
                    }.joinToString(" | "),
                    neededCategoriesCsv = commonCats.joinToString(",")
                )
            )
        }

        val maxFloor = maxOf(
            building?.totalFloors ?: 1,
            units.maxOfOrNull { it.floorNumber } ?: 1
        ).coerceIn(1, 30)

        val floors = (maxFloor downTo 1).map { floorNum ->
            val floorUnits = units.filter { it.floorNumber == floorNum }.sortedBy { it.unitNumber }
            val unitItems = floorUnits.map { unit ->
                val unitVisitors = activeInsideVisitors.filter { it.unitNumber == unit.unitNumber }
                val unitOrders = openRepairOrders.filter {
                    it.unitNumber == unit.unitNumber && it.scope == RepairOrderScope.PRIVATE_UNIT
                }
                val unitTickets = unitTicketsByNum[unit.unitNumber].orEmpty()
                val unitTechs = technicians.filter { tech ->
                    val ord = activeOrdersByTechId[tech.id]
                    ord != null && ord.unitNumber == unit.unitNumber && ord.scope == RepairOrderScope.PRIVATE_UNIT
                }
                UnitPresenceItem(
                    unit = unit,
                    insideVisitors = unitVisitors,
                    activeOrders = unitOrders,
                    assignedTechs = unitTechs,
                    openTickets = unitTickets,
                    activeRequestCount = unitOrders.size + unitTickets.size
                )
            }
            FloorPresenceSummary(
                floorNumber = floorNum,
                units = unitItems,
                visitorsCount = unitItems.sumOf { it.insideVisitors.size },
                activeTechsCount = unitItems.sumOf { it.assignedTechs.size },
                activeHomesCount = unitItems.count { it.activeRequestCount > 0 }
            )
        }

        val commonZones = buildCommonZones(activeInsideVisitors, commonOpenOrders, technicians, activeOrdersByTechId)

        return PresenceMapSnapshot(
            buildingName = bName,
            buildingAddress = bAddr,
            buildingLat = bLat,
            buildingLng = bLng,
            pins = pins,
            floors = floors,
            commonZones = commonZones,
            insideVisitorsCount = activeInsideVisitors.size,
            totalResidentsCount = units.sumOf { it.personCount },
            onlineTechsCount = technicians.count { it.isOnline },
            dispatchedTechsCount = activeOrdersByTechId.size,
            activeServiceHomesCount = activeHomesCount,
            activeOffersCount = availableOffers.size
        )
    }

    private fun buildCommonZones(
        activeInsideVisitors: List<VisitorLogEntity>,
        commonOrders: List<RepairOrderEntity>,
        technicians: List<TechnicianEntity>,
        activeOrdersByTechId: Map<String, RepairOrderEntity>
    ): List<CommonZonePresence> = listOf(
        CommonZonePresence(
            zoneId = "zone-lobby",
            title = "لابی و نگهبانی",
            subtitle = "ورودی اصلی و مهمانان",
            visitors = activeInsideVisitors.filter {
                !it.visitPurpose.equals("SERVICE", true) && !it.notes.contains("پارکینگ")
            },
            activeOrders = commonOrders.filter {
                it.serviceCategory in setOf(RepairServiceCategory.GENERAL, RepairServiceCategory.ELECTRICAL)
            },
            technicians = technicians.filter { tech ->
                val ord = activeOrdersByTechId[tech.id]
                ord != null && ord.scope == RepairOrderScope.COMMON_AREA &&
                    ord.serviceCategory in setOf(RepairServiceCategory.GENERAL, RepairServiceCategory.ELECTRICAL)
            }
        ),
        CommonZonePresence(
            zoneId = "zone-parking",
            title = "پارکینگ و رمپ ورودی",
            subtitle = "درب ریموتی و پارکینگ مهمان",
            visitors = activeInsideVisitors.filter { it.notes.contains("پارکینگ") },
            activeOrders = commonOrders.filter { it.serviceCategory == RepairServiceCategory.PARKING_GATE },
            technicians = technicians.filter { tech ->
                val ord = activeOrdersByTechId[tech.id]
                (ord != null && ord.serviceCategory == RepairServiceCategory.PARKING_GATE) ||
                    tech.currentZone.contains("پارکینگ")
            }
        ),
        CommonZonePresence(
            zoneId = "zone-elevator-hvac",
            title = "آسانسور و موتورخانه",
            subtitle = "تأسیسات مرکزی و چاهک آسانسور",
            visitors = activeInsideVisitors.filter { it.visitPurpose.equals("SERVICE", true) },
            activeOrders = commonOrders.filter {
                it.serviceCategory in setOf(
                    RepairServiceCategory.ELEVATOR,
                    RepairServiceCategory.HVAC,
                    RepairServiceCategory.PLUMBING
                )
            },
            technicians = technicians.filter { tech ->
                val ord = activeOrdersByTechId[tech.id]
                ord != null && ord.scope == RepairOrderScope.COMMON_AREA &&
                    ord.serviceCategory in setOf(
                        RepairServiceCategory.ELEVATOR,
                        RepairServiceCategory.HVAC,
                        RepairServiceCategory.PLUMBING
                    )
            }
        )
    )

    private fun inferVisitorZone(visitor: VisitorLogEntity, floor: Int): String = when {
        visitor.notes.contains("پارکینگ") -> "پارکینگ ساختمان (واحد ${visitor.unitNumber})"
        visitor.notes.contains("موتورخانه") || visitor.notes.contains("آسانسور") -> "آسانسور و موتورخانه"
        else -> "طبقه $floor • واحد ${visitor.unitNumber}"
    }

    private fun inferCommonZoneForCategory(category: String): String = when (category) {
        RepairServiceCategory.PARKING_GATE -> "پارکینگ و رمپ ورودی"
        RepairServiceCategory.ELEVATOR -> "چاهک و موتورخانه آسانسور"
        RepairServiceCategory.HVAC, RepairServiceCategory.PLUMBING -> "موتورخانه و تأسیسات مرکزی"
        else -> "لابی و مشاعات ساختمان"
    }
}
