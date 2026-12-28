package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BuildingEntity
import com.example.data.model.ChargeRuleEntity
import com.example.data.model.FinancialPeriodEntity
import androidx.compose.ui.graphics.Color
import com.example.ui.components.GlassTier
import com.example.ui.components.IranProvinceCitySelector
import com.example.ui.components.LiquidGlassAmbientBackground
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.ManualGpsCoordinateEditor
import com.example.ui.components.PHomeBrandIcon
import com.example.ui.components.liquidGlassTextFieldColors
import com.example.ui.theme.StatusError
import com.example.ui.viewmodel.InitialBuildingSetupInput
import com.example.util.DeviceGeoPoint
import com.example.util.DeviceLocationTracker
import com.example.util.IranLocationsCatalog
import com.example.util.LocationFetchResult

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InitialBuildingSetupScreen(
    building: BuildingEntity?,
    chargeRule: ChargeRuleEntity?,
    currentPeriod: FinancialPeriodEntity?,
    snackbarHostState: SnackbarHostState,
    onSubmitSetup: (InitialBuildingSetupInput) -> Unit,
    onShowMessage: (String) -> Unit,
    onLogoutClick: () -> Unit,
    isCloudConnected: Boolean = false,
    isDiscoveringCloudBuilding: Boolean = false,
    onRecoverFromCloud: () -> Unit = {},
    onJoinWithInviteClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    var buildingName by remember(building?.id) { mutableStateOf(building?.name ?: "") }
    var managerName by remember(building?.id) { mutableStateOf(building?.managerName ?: "") }
    var managerPhone by remember(building?.id) { mutableStateOf(building?.managerPhone ?: "") }
    var address by remember(building?.id) { mutableStateOf(building?.address ?: "") }
    var totalFloorsText by remember(building?.id) {
        mutableStateOf(building?.totalFloors?.takeIf { it > 0 }?.toString() ?: "")
    }
    var totalUnitsText by remember(building?.id) {
        mutableStateOf(building?.totalUnits?.takeIf { it > 0 }?.toString() ?: "")
    }
    var totalAreaText by remember(building?.id) {
        mutableStateOf(building?.totalAreaSqm?.takeIf { it > 0.0 }?.toInt()?.toString() ?: "")
    }
    var latitude by remember(building?.id) { mutableDoubleStateOf(building?.latitude ?: 35.7575) }
    var longitude by remember(building?.id) { mutableDoubleStateOf(building?.longitude ?: 51.4380) }
    var calculationFormula by remember(chargeRule?.id, building?.id) {
        mutableStateOf(chargeRule?.calculationFormula ?: building?.chargeCalculationType ?: "BY_AREA")
    }
    var baseAmountText by remember(chargeRule?.id, building?.id) {
        mutableStateOf((chargeRule?.baseAmount ?: building?.baseCharge)?.takeIf { it > 0L }?.toString() ?: "")
    }
    var ratePerSqmText by remember(chargeRule?.id, building?.id) {
        mutableStateOf((chargeRule?.ratePerSqm ?: building?.ratePerSqm)?.takeIf { it > 0L }?.toString() ?: "")
    }
    var ratePerPersonText by remember(chargeRule?.id, building?.id) {
        mutableStateOf((chargeRule?.ratePerPerson ?: building?.ratePerPerson)?.takeIf { it > 0L }?.toString() ?: "")
    }
    var billingCycle by remember(chargeRule?.id) { mutableStateOf(chargeRule?.billingCycle ?: "ماهانه") }
    var periodName by remember(currentPeriod?.id) { mutableStateOf(currentPeriod?.periodName ?: "") }
    var rules by remember(building?.id) { mutableStateOf(building?.rules ?: "") }
    var autoCreateMissingUnits by remember { mutableStateOf(true) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var isFetchingGps by remember { mutableStateOf(false) }
    var lastCapturedGpsPoint by remember { mutableStateOf<DeviceGeoPoint?>(null) }
    var isLocationServicesDisabled by remember {
        mutableStateOf(!DeviceLocationTracker.isLocationEnabled(context))
    }

    val fetchCurrentGps = {
        isFetchingGps = true
        DeviceLocationTracker.requestCurrentLocation(context) { result ->
            isFetchingGps = false
            when (result) {
                is LocationFetchResult.Success -> {
                    isLocationServicesDisabled = false
                    lastCapturedGpsPoint = result.point
                    latitude = result.point.latitude
                    longitude = result.point.longitude
                    onShowMessage(
                        "موقعیت واقعی GPS ثبت شد (${DeviceLocationTracker.providerLabelPersian(result.point.provider)})."
                    )
                }
                is LocationFetchResult.LocationServicesDisabled -> {
                    isLocationServicesDisabled = true
                    onShowMessage("سرویس مکان‌یاب گوشی خاموش است. از دکمه تنظیمات مکان آن را روشن کنید.")
                }
                is LocationFetchResult.Unavailable -> {
                    isLocationServicesDisabled = !DeviceLocationTracker.isLocationEnabled(context)
                    val lastKnown = result.lastKnown
                    if (lastKnown != null) {
                        lastCapturedGpsPoint = lastKnown
                        latitude = lastKnown.latitude
                        longitude = lastKnown.longitude
                        onShowMessage("سیگنال جدید دریافت نشد؛ آخرین مختصات ثبت‌شده دستگاه اعمال شد.")
                    } else {
                        onShowMessage("دریافت موقعیت GPS ممکن نشد. مکان گوشی را بررسی یا مختصات را دستی وارد کنید.")
                    }
                }
                LocationFetchResult.PermissionDenied -> {
                    onShowMessage("دسترسی موقعیت مکانی داده نشد.")
                }
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.any { it }) {
            fetchCurrentGps()
        } else {
            onShowMessage("دسترسی موقعیت مکانی برای ثبت GPS ساختمان داده نشد.")
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = Color.Transparent,
        modifier = modifier.testTag("initial_building_setup_screen")
    ) { innerPadding ->
        LiquidGlassAmbientBackground(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    LiquidGlassCard(
                        shape = RoundedCornerShape(26.dp),
                        tier = GlassTier.FLOATING,
                        accentTint = MaterialTheme.colorScheme.primary,
                        elevation = 10.dp,
                        borderWidth = 1.2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                                    PHomeBrandIcon(
                                        size = 42.dp,
                                        shape = RoundedCornerShape(13.dp),
                                        contentDescription = "P-Home",
                                        borderWidth = 1.dp,
                                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                    )
                                    Column {
                                        Text(
                                            text = "ثبت اطلاعات اولیه ساختمان",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "گام نخست پیش از ورود به پنل مدیریتی",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = onLogoutClick,
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_setup_logout")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("خروج", fontSize = 12.sp)
                                }
                            }
                            Text(
                                text = "مشخصات ساختمان، تعداد واحدها، موقعیت مکانی و فرمول شارژ واقعی مجتمع را برای راه‌اندازی سیستم وارد کنید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    InitialSetupCloudRecoveryCard(
                        isCloudConnected = isCloudConnected,
                        isDiscoveringCloudBuilding = isDiscoveringCloudBuilding,
                        onRecoverFromCloud = onRecoverFromCloud,
                        onJoinWithInviteClick = onJoinWithInviteClick
                    )

                    LiquidGlassCard(
                        shape = RoundedCornerShape(24.dp),
                        tier = GlassTier.DENSE,
                        elevation = 8.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("۱. هویت و ساختار ساختمان", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        OutlinedTextField(
                            value = buildingName,
                            onValueChange = { buildingName = it; validationError = null },
                            label = { Text("نام ساختمان / مجتمع *") },
                            leadingIcon = { Icon(Icons.Default.Apartment, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("setup_building_name")
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = managerName,
                                onValueChange = { managerName = it; validationError = null },
                                label = { Text("نام مدیر *") },
                                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("setup_manager_name")
                            )
                            OutlinedTextField(
                                value = managerPhone,
                                onValueChange = { managerPhone = it; validationError = null },
                                label = { Text("شماره تماس مدیر *") },
                                leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("setup_manager_phone")
                            )
                        }
                        IranProvinceCitySelector(
                            address = address,
                            onAddressChange = { address = it; validationError = null },
                            latitude = latitude,
                            longitude = longitude,
                            onCityCoordinatesSuggested = { lat, lng ->
                                latitude = lat
                                longitude = lng
                            },
                            testTagPrefix = "setup"
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = totalUnitsText,
                                onValueChange = { totalUnitsText = it.filter { ch -> ch.isDigit() }; validationError = null },
                                label = { Text("تعداد واحد *") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("setup_total_units")
                            )
                            OutlinedTextField(
                                value = totalFloorsText,
                                onValueChange = { totalFloorsText = it.filter { ch -> ch.isDigit() }; validationError = null },
                                label = { Text("تعداد طبقات *") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("setup_total_floors")
                            )
                            OutlinedTextField(
                                value = totalAreaText,
                                onValueChange = { totalAreaText = it.filter { ch -> ch.isDigit() || ch == '.' }; validationError = null },
                                label = { Text("متراژ کل *") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("setup_total_area")
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("ایجاد خودکار واحدهای مجتمع", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                                    Text("واحدهای شماره‌گذاری‌شده تا سقف تعداد کل به صورت خودکار ساخته شوند", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(
                                    checked = autoCreateMissingUnits,
                                    onCheckedChange = { autoCreateMissingUnits = it },
                                    modifier = Modifier.testTag("setup_auto_create_units_switch")
                                )
                            }
                        }
                    }
                }

                LiquidGlassCard(
                    shape = RoundedCornerShape(24.dp),
                    tier = GlassTier.DENSE,
                    elevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("۲. موقعیت مکانی روی نقشه", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        ManualGpsCoordinateEditor(
                            latitude = latitude,
                            longitude = longitude,
                            isFetchingGps = isFetchingGps,
                            lastCapturedPoint = lastCapturedGpsPoint,
                            isLocationServicesDisabled = isLocationServicesDisabled,
                            onCoordinatesChange = { lat, lng ->
                                latitude = lat
                                longitude = lng
                            },
                            onCaptureGps = {
                                if (DeviceLocationTracker.hasLocationPermission(context)) {
                                    fetchCurrentGps()
                                } else {
                                    locationPermissionLauncher.launch(DeviceLocationTracker.FOREGROUND_PERMISSIONS)
                                }
                            },
                            testTagPrefix = "setup"
                        )
                    }
                }

                InitialSetupChargeRulesCard(
                    calculationFormula = calculationFormula,
                    onCalculationFormulaChange = { calculationFormula = it },
                    baseAmountText = baseAmountText,
                    onBaseAmountChange = { baseAmountText = it },
                    ratePerSqmText = ratePerSqmText,
                    onRatePerSqmChange = { ratePerSqmText = it },
                    ratePerPersonText = ratePerPersonText,
                    onRatePerPersonChange = { ratePerPersonText = it },
                    periodName = periodName,
                    onPeriodNameChange = { periodName = it },
                    rules = rules,
                    onRulesChange = { rules = it }
                )

                if (!validationError.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StatusError.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = validationError.orEmpty(),
                            color = StatusError,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        val parsedUnits = totalUnitsText.toIntOrNull()
                        val parsedFloors = totalFloorsText.toIntOrNull()
                        val parsedArea = totalAreaText.toDoubleOrNull()
                        val parsedBase = baseAmountText.toLongOrNull() ?: 0L
                        val parsedSqm = ratePerSqmText.toLongOrNull() ?: 0L
                        val parsedPerson = ratePerPersonText.toLongOrNull() ?: 0L
                        val parsedAddress = IranLocationsCatalog.parseAddress(address)
                        when {
                            buildingName.isBlank() -> validationError = "لطفاً نام ساختمان یا مجتمع را وارد کنید."
                            managerName.isBlank() -> validationError = "لطفاً نام مدیر ساختمان را وارد کنید."
                            managerPhone.isBlank() -> validationError = "لطفاً شماره تماس مدیر را وارد کنید."
                            parsedAddress.provinceName.isBlank() || parsedAddress.cityName.isBlank() ->
                                validationError = "لطفاً استان و شهر ساختمان را از فهرست انتخاب کنید."
                            address.isBlank() -> validationError = "لطفاً آدرس ساختمان را وارد کنید."
                            parsedUnits == null || parsedUnits <= 0 -> validationError = "تعداد واحدها باید بیشتر از صفر باشد."
                            parsedFloors == null || parsedFloors <= 0 -> validationError = "تعداد طبقات باید بیشتر از صفر باشد."
                            parsedArea == null || parsedArea <= 0.0 -> validationError = "متراژ کل ساختمان را معتبر وارد کنید."
                            (calculationFormula == "FIXED" || calculationFormula == "COMPOSITE") && parsedBase <= 0L ->
                                validationError = "مبلغ شارژ پایه را وارد کنید."
                            (calculationFormula == "BY_AREA" || calculationFormula == "COMPOSITE") && parsedSqm <= 0L ->
                                validationError = "نرخ هر متر مربع را وارد کنید."
                            (calculationFormula == "BY_PERSON_COUNT" || calculationFormula == "COMPOSITE") && parsedPerson <= 0L ->
                                validationError = "نرخ هر نفر را وارد کنید."
                            else -> onSubmitSetup(
                                InitialBuildingSetupInput(
                                    buildingName = buildingName.trim(),
                                    managerName = managerName.trim(),
                                    managerPhone = managerPhone.trim(),
                                    address = address.trim(),
                                    totalFloors = parsedFloors,
                                    totalUnits = parsedUnits,
                                    totalAreaSqm = parsedArea,
                                    latitude = latitude,
                                    longitude = longitude,
                                    calculationFormula = calculationFormula,
                                    baseAmount = parsedBase,
                                    ratePerSqm = parsedSqm,
                                    ratePerPerson = parsedPerson,
                                    billingCycle = billingCycle,
                                    periodName = periodName.trim(),
                                    rules = rules.trim(),
                                    autoCreateMissingUnits = autoCreateMissingUnits
                                )
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("btn_complete_initial_building_setup")
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("ثبت اطلاعات ساختمان و ورود به پنل مدیریت", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                }
            }
        }
    }
}
