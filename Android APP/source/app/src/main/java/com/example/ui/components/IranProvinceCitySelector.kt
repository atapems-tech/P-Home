package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.util.IranLocationsCatalog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IranProvinceCitySelector(
    address: String,
    onAddressChange: (String) -> Unit,
    latitude: Double? = null,
    longitude: Double? = null,
    onCityCoordinatesSuggested: ((Double, Double) -> Unit)? = null,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    val parsedInitial = remember { IranLocationsCatalog.parseAddress(address) }
    var selectedProvince by remember { mutableStateOf(parsedInitial.provinceName) }
    var selectedCity by remember { mutableStateOf(parsedInitial.cityName) }
    var addressDetail by remember { mutableStateOf(parsedInitial.detail) }
    var lastEmittedAddress by remember { mutableStateOf(address) }

    LaunchedEffect(address) {
        if (address != lastEmittedAddress) {
            val parsed = IranLocationsCatalog.parseAddress(address)
            selectedProvince = parsed.provinceName
            selectedCity = parsed.cityName
            addressDetail = parsed.detail
            lastEmittedAddress = address
        }
    }

    var provinceExpanded by remember { mutableStateOf(false) }
    var provinceQuery by remember { mutableStateOf("") }
    var cityExpanded by remember { mutableStateOf(false) }
    var cityQuery by remember { mutableStateOf("") }

    fun emitUpdatedAddress(
        province: String = selectedProvince,
        city: String = selectedCity,
        detail: String = addressDetail
    ) {
        val formatted = IranLocationsCatalog.formatAddress(province, city, detail)
        lastEmittedAddress = formatted
        onAddressChange(formatted)
    }

    fun applyCitySuggestion(province: String, city: String, forceApply: Boolean = false) {
        val callback = onCityCoordinatesSuggested ?: return
        val coords = IranLocationsCatalog.resolveCoordinates(province, city) ?: return
        val isCurrentlyDefault = latitude == null || longitude == null || isDefaultFallbackLocation(latitude, longitude)
        if (forceApply || isCurrentlyDefault) {
            callback(coords.first, coords.second)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val sideBySide = maxWidth >= 460.dp

            @Composable
            fun ProvinceDropdown(fieldModifier: Modifier) {
                val filteredProvinces = remember(provinceQuery) {
                    IranLocationsCatalog.searchProvinces(provinceQuery)
                }
                val displayText = if (provinceExpanded) provinceQuery else selectedProvince

                ExposedDropdownMenuBox(
                    expanded = provinceExpanded,
                    onExpandedChange = { next ->
                        provinceExpanded = next
                        if (next) provinceQuery = ""
                    },
                    modifier = fieldModifier
                ) {
                    OutlinedTextField(
                        value = displayText,
                        onValueChange = { typed ->
                            provinceQuery = typed
                            if (!provinceExpanded) provinceExpanded = true
                        },
                        label = { Text("استان *") },
                        placeholder = {
                            Text(
                                if (selectedProvince.isNotBlank()) "جستجو... (فعلی: $selectedProvince)"
                                else "جستجو و انتخاب استان"
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (provinceExpanded) Icons.Default.Search else Icons.Default.Map,
                                contentDescription = null
                            )
                        },
                        trailingIcon = {
                            Row {
                                if ((provinceExpanded && provinceQuery.isNotEmpty()) ||
                                    (!provinceExpanded && selectedProvince.isNotEmpty())
                                ) {
                                    IconButton(
                                        onClick = {
                                            if (provinceExpanded && provinceQuery.isNotEmpty()) {
                                                provinceQuery = ""
                                            } else {
                                                selectedProvince = ""
                                                selectedCity = ""
                                                provinceQuery = ""
                                                emitUpdatedAddress(province = "", city = "")
                                            }
                                        },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "پاک کردن استان", modifier = Modifier.size(18.dp))
                                    }
                                }
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = provinceExpanded)
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryEditable, enabled = true)
                            .testTag("${testTagPrefix}_province_dropdown")
                    )

                    ExposedDropdownMenu(
                        expanded = provinceExpanded,
                        onDismissRequest = {
                            provinceExpanded = false
                            provinceQuery = ""
                        },
                        modifier = Modifier.heightIn(max = 280.dp)
                    ) {
                        if (filteredProvinces.isEmpty()) {
                            DropdownMenuItem(
                                text = { Text("استانی با این نام یافت نشد", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                                onClick = {},
                                enabled = false
                            )
                        } else {
                            filteredProvinces.forEach { province ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = province.name,
                                            fontWeight = if (province.name == selectedProvince) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        val changed = selectedProvince != province.name
                                        selectedProvince = province.name
                                        if (changed) selectedCity = ""
                                        provinceExpanded = false
                                        provinceQuery = ""
                                        emitUpdatedAddress(province = province.name, city = if (changed) "" else selectedCity)
                                        applyCitySuggestion(province.name, "")
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("${testTagPrefix}_province_item_${province.name}")
                                )
                            }
                        }
                    }
                }
            }

            @Composable
            fun CityDropdown(fieldModifier: Modifier) {
                val filteredCities = remember(selectedProvince, cityQuery) {
                    IranLocationsCatalog.searchCities(
                        provinceName = selectedProvince.ifBlank { null },
                        query = cityQuery
                    )
                }
                val displayText = if (cityExpanded) cityQuery else selectedCity

                ExposedDropdownMenuBox(
                    expanded = cityExpanded,
                    onExpandedChange = { next ->
                        cityExpanded = next
                        if (next) cityQuery = ""
                    },
                    modifier = fieldModifier
                ) {
                    OutlinedTextField(
                        value = displayText,
                        onValueChange = { typed ->
                            cityQuery = typed
                            if (!cityExpanded) cityExpanded = true
                        },
                        label = { Text("شهر *") },
                        placeholder = {
                            Text(
                                when {
                                    selectedCity.isNotBlank() -> "جستجو... (فعلی: $selectedCity)"
                                    selectedProvince.isNotBlank() -> "جستجوی شهر در $selectedProvince"
                                    else -> "جستجوی نام شهر در سراسر ایران"
                                }
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (cityExpanded) Icons.Default.Search else Icons.Default.LocationCity,
                                contentDescription = null
                            )
                        },
                        trailingIcon = {
                            Row {
                                if ((cityExpanded && cityQuery.isNotEmpty()) ||
                                    (!cityExpanded && selectedCity.isNotEmpty())
                                ) {
                                    IconButton(
                                        onClick = {
                                            if (cityExpanded && cityQuery.isNotEmpty()) {
                                                cityQuery = ""
                                            } else {
                                                selectedCity = ""
                                                cityQuery = ""
                                                emitUpdatedAddress(city = "")
                                            }
                                        },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "پاک کردن شهر", modifier = Modifier.size(18.dp))
                                    }
                                }
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = cityExpanded)
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryEditable, enabled = true)
                            .testTag("${testTagPrefix}_city_dropdown")
                    )

                    ExposedDropdownMenu(
                        expanded = cityExpanded,
                        onDismissRequest = {
                            cityExpanded = false
                            cityQuery = ""
                        },
                        modifier = Modifier.heightIn(max = 280.dp)
                    ) {
                        if (filteredCities.isEmpty()) {
                            if (cityQuery.isNotBlank()) {
                                DropdownMenuItem(
                                    text = { Text("ثبت «${cityQuery.trim()}» به‌عنوان نام شهر/بخش") },
                                    onClick = {
                                        val customCity = cityQuery.trim()
                                        selectedCity = customCity
                                        cityExpanded = false
                                        cityQuery = ""
                                        emitUpdatedAddress(city = customCity)
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            } else {
                                DropdownMenuItem(
                                    text = { Text("شهری یافت نشد", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                                    onClick = {},
                                    enabled = false
                                )
                            }
                        } else {
                            filteredCities.take(80).forEach { entry ->
                                val rowLabel = if (selectedProvince.isBlank()) {
                                    "${entry.city} (${entry.province.name})"
                                } else {
                                    entry.city
                                }
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = rowLabel,
                                            fontWeight = if (entry.city == selectedCity) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        selectedProvince = entry.province.name
                                        selectedCity = entry.city
                                        cityExpanded = false
                                        cityQuery = ""
                                        emitUpdatedAddress(province = entry.province.name, city = entry.city)
                                        applyCitySuggestion(entry.province.name, entry.city)
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("${testTagPrefix}_city_item_${entry.city}")
                                )
                            }
                        }
                    }
                }
            }

            if (sideBySide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ProvinceDropdown(Modifier.weight(1f))
                    CityDropdown(Modifier.weight(1f))
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ProvinceDropdown(Modifier.fillMaxWidth())
                    CityDropdown(Modifier.fillMaxWidth())
                }
            }
        }

        OutlinedTextField(
            value = addressDetail,
            onValueChange = { next ->
                addressDetail = next
                emitUpdatedAddress(detail = next)
            },
            label = { Text("نشانی دقیق (محله، خیابان، کوچه، پلاک) *") },
            leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
            minLines = 2,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("${testTagPrefix}_address_detail")
        )

        if (onCityCoordinatesSuggested != null && selectedProvince.isNotBlank() && selectedCity.isNotBlank()) {
            TextButton(
                onClick = { applyCitySuggestion(selectedProvince, selectedCity, forceApply = true) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("${testTagPrefix}_city_coords_button")
            ) {
                Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("تنظیم مرکز نقشه روی شهر $selectedCity", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
