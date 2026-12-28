package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AuditLogEntity
import com.example.data.model.BuildingEntity
import com.example.data.model.ChargeRuleEntity
import com.example.data.sync.StoreAndForwardRelay
import com.example.ui.components.LiquidGlassSegmentedBar
import com.example.ui.components.LiquidGlassTabItem
import com.example.ui.components.liquidTabTransitionSpec
import com.example.ui.theme.LocalGlassColors
import com.example.ui.theme.LocalUiAppearance
import com.example.ui.viewmodel.ManagerQrState
import com.example.util.DeviceGeoPoint
import com.example.util.DeviceLocationTracker
import com.example.util.LocationFetchResult

@Composable
fun BuildingManagementScreen(
    building: BuildingEntity?,
    chargeRule: ChargeRuleEntity?,
    qrState: ManagerQrState?,
    auditLogs: List<AuditLogEntity>,
    isManagerOnline: Boolean,
    lastSyncTimestamp: Long,
    relay: StoreAndForwardRelay,
    onSaveBuildingSettings: (
        name: String,
        address: String,
        totalUnits: Int,
        totalAreaSqm: Double,
        managerPhone: String,
        rules: String,
        calculationFormula: String,
        baseAmount: Long,
        ratePerSqm: Long,
        ratePerPerson: Long,
        billingCycle: String,
        managerName: String,
        totalFloors: Int,
        latitude: Double?,
        longitude: Double?
    ) -> Unit,
    onRegenerateQr: (validDays: Int) -> Unit,
    onTriggerManualSync: () -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    isCloudConnected: Boolean = false,
    onSaveBuildingLocation: (Double, Double) -> Unit = { _, _ -> },
    onReopenInitialSetup: () -> Unit = {},
    onOpenPeriodSettings: (() -> Unit)? = null,
    onOpenBankSettings: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val animationsEnabled = LocalUiAppearance.current.animationsEnabled
    val clipboardManager = LocalClipboardManager.current
    val managementTabs = remember {
        listOf(
            LiquidGlassTabItem("مشخصات", "mgmt_tab_specs", icon = Icons.Default.Apartment),
            LiquidGlassTabItem("کد QR", "mgmt_tab_qr", icon = Icons.Default.QrCode2),
            LiquidGlassTabItem("رله و لاگ", "mgmt_tab_relay", icon = Icons.Default.Security)
        )
    }

    var selectedTabIndex by remember { mutableIntStateOf(0) }

    var buildingName by remember(building) { mutableStateOf(building?.name ?: "") }
    var managerName by remember(building) { mutableStateOf(building?.managerName ?: "") }
    var managerPhone by remember(building) { mutableStateOf(building?.managerPhone ?: "") }
    var address by remember(building) { mutableStateOf(building?.address ?: "") }
    var totalUnits by remember(building) { mutableStateOf(building?.totalUnits?.takeIf { it > 0 }?.toString() ?: "") }
    var totalFloors by remember(building) { mutableStateOf(building?.totalFloors?.takeIf { it > 0 }?.toString() ?: "") }
    var totalAreaSqm by remember(building) { mutableStateOf(building?.totalAreaSqm?.takeIf { it > 0.0 }?.toString() ?: "") }
    var latitude by remember(building) { mutableDoubleStateOf(building?.latitude ?: 35.7575) }
    var longitude by remember(building) { mutableDoubleStateOf(building?.longitude ?: 51.4380) }
    var isFetchingGps by remember { mutableStateOf(false) }
    var lastCapturedGpsPoint by remember { mutableStateOf<DeviceGeoPoint?>(null) }
    var isLocationServicesDisabled by remember {
        mutableStateOf(!DeviceLocationTracker.isLocationEnabled(context))
    }
    var rules by remember(building) { mutableStateOf(building?.rules ?: "") }

    val captureBuildingGps = {
        isFetchingGps = true
        DeviceLocationTracker.requestCurrentLocation(context) { result ->
            isFetchingGps = false
            when (result) {
                is LocationFetchResult.Success -> {
                    isLocationServicesDisabled = false
                    lastCapturedGpsPoint = result.point
                    latitude = result.point.latitude
                    longitude = result.point.longitude
                    onSaveBuildingLocation(result.point.latitude, result.point.longitude)
                }
                is LocationFetchResult.LocationServicesDisabled -> {
                    isLocationServicesDisabled = true
                    onShowMessage("سرویس مکان‌یاب گوشی خاموش است. لطفاً آن را در تنظیمات مکان روشن کنید.")
                }
                is LocationFetchResult.Unavailable -> {
                    isLocationServicesDisabled = !DeviceLocationTracker.isLocationEnabled(context)
                    val lastKnown = result.lastKnown
                    if (lastKnown != null) {
                        lastCapturedGpsPoint = lastKnown
                        latitude = lastKnown.latitude
                        longitude = lastKnown.longitude
                        onSaveBuildingLocation(lastKnown.latitude, lastKnown.longitude)
                    } else {
                        onShowMessage("دریافت موقعیت GPS ممکن نشد.")
                    }
                }
                LocationFetchResult.PermissionDenied -> {
                    onShowMessage("دسترسی موقعیت مکانی داده نشد.")
                }
            }
        }
    }

    val gpsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.any { it }) captureBuildingGps() else onShowMessage("دسترسی موقعیت مکانی داده نشد.")
    }

    var calculationFormula by remember(chargeRule, building) {
        mutableStateOf(chargeRule?.calculationFormula ?: building?.chargeCalculationType ?: "BY_AREA")
    }
    var baseAmount by remember(chargeRule, building) {
        mutableStateOf((chargeRule?.baseAmount ?: building?.baseCharge)?.takeIf { it > 0L }?.toString() ?: "")
    }
    var ratePerSqm by remember(chargeRule, building) {
        mutableStateOf((chargeRule?.ratePerSqm ?: building?.ratePerSqm)?.takeIf { it > 0L }?.toString() ?: "")
    }
    var ratePerPerson by remember(chargeRule, building) {
        mutableStateOf((chargeRule?.ratePerPerson ?: building?.ratePerPerson)?.takeIf { it > 0L }?.toString() ?: "")
    }
    var billingCycle by remember(chargeRule) {
        mutableStateOf(chargeRule?.billingCycle ?: "ماهانه")
    }

    val bldId = building?.id.orEmpty()

    Column(
        modifier = modifier.fillMaxSize()
    ) {
        Surface(
            tonalElevation = 0.dp,
            color = LocalGlassColors.current.floatingFillTop.copy(alpha = 0.88f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("btn_back_from_management")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "بازگشت به داشبورد",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "مدیریت و ثبت اطلاعات ساختمان",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                    Text(
                        text = "ثبت مشخصات مجتمع و صدور کدهای QR یک‌روزه ساکنان",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }
        }

        LiquidGlassSegmentedBar(
            items = managementTabs,
            selectedIndex = selectedTabIndex,
            onSelect = { selectedTabIndex = it },
            labelFontSize = 11.sp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("mgmt_tab_row")
        )

        AnimatedContent(
            targetState = selectedTabIndex,
            transitionSpec = { liquidTabTransitionSpec(isRtl, animationsEnabled) },
            label = "building_management_tab_transition",
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) { activeTab ->
        when (activeTab) {
            0 -> BuildingSpecsContent(
                buildingId = bldId,
                buildingName = buildingName,
                onBuildingNameChange = { buildingName = it },
                managerName = managerName,
                onManagerNameChange = { managerName = it },
                managerPhone = managerPhone,
                onManagerPhoneChange = { managerPhone = it },
                address = address,
                onAddressChange = { address = it },
                totalUnits = totalUnits,
                onTotalUnitsChange = { totalUnits = it },
                totalFloors = totalFloors,
                onTotalFloorsChange = { totalFloors = it },
                totalAreaSqm = totalAreaSqm,
                onTotalAreaSqmChange = { totalAreaSqm = it },
                rules = rules,
                onRulesChange = { rules = it },
                calculationFormula = calculationFormula,
                onCalculationFormulaChange = { calculationFormula = it },
                baseAmount = baseAmount,
                onBaseAmountChange = { baseAmount = it },
                ratePerSqm = ratePerSqm,
                onRatePerSqmChange = { ratePerSqm = it },
                ratePerPerson = ratePerPerson,
                onRatePerPersonChange = { ratePerPerson = it },
                billingCycle = billingCycle,
                onBillingCycleChange = { billingCycle = it },
                latitude = latitude,
                longitude = longitude,
                isFetchingGps = isFetchingGps,
                lastCapturedGpsPoint = lastCapturedGpsPoint,
                isLocationServicesDisabled = isLocationServicesDisabled,
                onCoordinatesChange = { lat, lng ->
                    latitude = lat
                    longitude = lng
                },
                onCaptureGps = {
                    if (DeviceLocationTracker.hasLocationPermission(context)) {
                        captureBuildingGps()
                    } else {
                        gpsPermissionLauncher.launch(DeviceLocationTracker.FOREGROUND_PERMISSIONS)
                    }
                },
                onReopenInitialSetup = onReopenInitialSetup,
                onOpenPeriodSettings = onOpenPeriodSettings,
                onOpenBankSettings = onOpenBankSettings,
                onSave = {
                    val parsedUnits = totalUnits.toIntOrNull()
                    val parsedFloors = totalFloors.toIntOrNull()
                    val parsedArea = totalAreaSqm.toDoubleOrNull()
                    when {
                        buildingName.isBlank() -> onShowMessage("لطفاً نام ساختمان را وارد کنید.")
                        parsedUnits == null || parsedUnits <= 0 -> onShowMessage("تعداد واحدها باید بیشتر از صفر باشد.")
                        parsedFloors == null || parsedFloors <= 0 -> onShowMessage("تعداد طبقات باید بیشتر از صفر باشد.")
                        parsedArea == null || parsedArea <= 0.0 -> onShowMessage("متراژ کل ساختمان را معتبر وارد کنید.")
                        else -> onSaveBuildingSettings(
                            buildingName.trim(),
                            address.trim(),
                            parsedUnits,
                            parsedArea,
                            managerPhone.trim(),
                            rules.trim(),
                            calculationFormula,
                            baseAmount.toLongOrNull() ?: 0L,
                            ratePerSqm.toLongOrNull() ?: 0L,
                            ratePerPerson.toLongOrNull() ?: 0L,
                            billingCycle,
                            managerName.trim(),
                            parsedFloors,
                            latitude,
                            longitude
                        )
                    }
                },
                onCopyBuildingId = {
                    if (bldId.isBlank()) {
                        onShowMessage("پس از ذخیره اطلاعات ساختمان، شناسه یکتا صادر می‌شود.")
                    } else {
                        clipboardManager.setText(AnnotatedString(bldId))
                        onShowMessage("شناسه یکتای ساختمان ($bldId) کپی شد.")
                    }
                }
            )
            1 -> OneDayQrGeneratorContent(
                building = building,
                qrState = qrState,
                relay = relay,
                onRegenerate = { days -> onRegenerateQr(days) },
                onCopy = { label, value ->
                    clipboardManager.setText(AnnotatedString(value))
                    onShowMessage("$label در حافظه کپی شد.")
                }
            )
            2 -> RelayAndAuditContent(
                isManagerOnline = isManagerOnline,
                lastSyncTimestamp = lastSyncTimestamp,
                auditLogs = auditLogs,
                relay = relay,
                onManualSync = onTriggerManualSync,
                isCloudConnected = isCloudConnected
            )
        }
        }
    }
}
