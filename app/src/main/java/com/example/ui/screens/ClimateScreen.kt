package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BoliviaLocations
import com.example.data.DepartamentoBolivia
import com.example.data.ProvinciaBolivia
import com.example.model.AgriculturalLocation
import com.example.model.AgriculturalWeatherForecast
import com.example.model.AgroAlertRiskLevel
import com.example.model.AgroAlertType
import com.example.model.AgroClimateAlert
import com.example.model.AutoLocationStatus
import com.example.model.BoliviaTerritorialCatalog
import com.example.model.ConnectivityMode
import com.example.model.CropAlertProfile
import com.example.model.DailyForecastPoint
import com.example.model.ExploreLocationSelection
import com.example.model.HourlyForecastPoint
import com.example.model.WeatherUiState
import com.example.ui.components.ActiveLocationBanner
import com.example.ui.components.UrgencyPill
import com.example.ui.components.WeatherForecastChartsSection
import com.example.ui.theme.AzulCieloNasa
import com.example.ui.theme.AzulCieloSuave
import com.example.ui.theme.BlancoPuro
import com.example.ui.theme.BordeSutil
import com.example.ui.theme.DoradoAltiplano
import com.example.ui.theme.DoradoSuave
import com.example.ui.theme.FondoTierraClara
import com.example.ui.theme.TerracotaQuinua
import com.example.ui.theme.UrgenciaAmbar
import com.example.ui.theme.UrgenciaAmbarFondo
import com.example.ui.theme.UrgenciaRojo
import com.example.ui.theme.UrgenciaRojoFondo
import com.example.ui.theme.UrgenciaVerde
import com.example.ui.theme.UrgenciaVerdeFondo
import com.example.ui.theme.VerdeBosqueAndino
import com.example.ui.theme.VerdeHojaCultivo
import com.example.ui.theme.VerdeMentaSuave
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ClimateScreen(
    weatherUiState: WeatherUiState,
    activeLocation: AgriculturalLocation,
    selectedDepartment: DepartamentoBolivia,
    selectedProvince: ProvinciaBolivia,
    selectedCropProfile: CropAlertProfile,
    connectivityMode: ConnectivityMode,
    climateAlertsEnabled: Boolean = true,
    hasNotificationPermission: Boolean = true,
    lastAlertStatus: String? = null,
    onSelectDepartment: (String) -> Unit,
    onSelectProvince: (String) -> Unit,
    onSelectCropProfile: (CropAlertProfile) -> Unit,
    onRefreshWeather: () -> Unit,
    onChangeLocation: () -> Unit,
    onToggleClimateAlerts: (Boolean) -> Unit = {},
    onRequestNotificationPermission: () -> Unit = {},
    onTestClimateAlert: () -> Unit = {},
    autoLocationStatus: AutoLocationStatus? = null,
    onRefreshGps: (() -> Unit)? = null,
    territorialCatalog: BoliviaTerritorialCatalog? = null,
    exploreSelection: ExploreLocationSelection? = null,
    exploredLocation: AgriculturalLocation? = null,
    exploredWeatherState: WeatherUiState? = null,
    onSelectExploreDepartment: ((String) -> Unit)? = null,
    onSelectExploreProvince: ((String) -> Unit)? = null,
    onSelectExploreMunicipality: ((String) -> Unit)? = null,
    onConsultExploredWeather: (() -> Unit)? = null,
    onClearExploredWeather: (() -> Unit)? = null,
    onAdoptExploredLocation: (() -> Unit)? = null
) {
    var deptExpanded by remember { mutableStateOf(false) }
    var provExpanded by remember { mutableStateOf(false) }
    var munExpanded by remember { mutableStateOf(false) }

    val timeFormatter = remember {
        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.Builder().setLanguage("es").setRegion("BO").build())
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(FondoTierraClara)
            .testTag("climate_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // =========================================================================
        // BLOQUE 1: MI UBICACIÓN ACTUAL (AUTOMÁTICA / ACTIVA GLOBAL)
        // =========================================================================
        item {
            BlockSectionHeader(
                icon = Icons.Filled.MyLocation,
                title = stringResource(R.string.climate_my_location_title),
                subtitle = "Pronóstico en tiempo real Open-Meteo (America/La_Paz) según tu ubicación activa.",
                accentColor = VerdeBosqueAndino,
                modifier = Modifier.testTag("climate_my_location_section")
            )
        }

        item {
            ActiveLocationBanner(
                location = activeLocation,
                onChangeLocation = onChangeLocation,
                autoLocationStatus = autoLocationStatus,
                onRefreshGps = onRefreshGps
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = BlancoPuro),
                border = BorderStroke(1.2.dp, BordeSutil),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Climatización de tu Parcela",
                                style = MaterialTheme.typography.titleMedium,
                                color = VerdeBosqueAndino,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${activeLocation.municipalityName}, ${activeLocation.departmentName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = if (connectivityMode == ConnectivityMode.OFFLINE_CAMPO) DoradoSuave else AzulCieloSuave,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (connectivityMode == ConnectivityMode.OFFLINE_CAMPO) {
                                        Icons.Filled.CloudOff
                                    } else {
                                        Icons.Filled.CloudDone
                                    },
                                    contentDescription = null,
                                    tint = VerdeBosqueAndino,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (connectivityMode == ConnectivityMode.OFFLINE_CAMPO) "Modo Campo" else "Open-Meteo",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VerdeBosqueAndino,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onRefreshWeather,
                            colors = ButtonDefaults.buttonColors(containerColor = VerdeBosqueAndino),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("refresh_open_meteo_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Actualizar clima", maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = onChangeLocation,
                            border = BorderStroke(1.2.dp, AzulCieloNasa),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("open_full_location_from_clima_button")
                        ) {
                            Icon(Icons.Filled.LocationOn, contentDescription = null, tint = AzulCieloNasa, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Editar parcela", color = AzulCieloNasa, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        // Contenido de Bloque 1 según WeatherUiState (siempre coincidente con activeLocation)
        val expectedLocationKey = AgriculturalWeatherForecast.buildLocationKey(activeLocation)
        val expectedLocationLabel = activeLocation.hierarchyLine()
        fun matchesLocationLabelOrKey(stateKey: String, stateLabel: String, allowBlank: Boolean): Boolean {
            if (stateKey.isNotBlank()) return stateKey == expectedLocationKey
            if (allowBlank && stateLabel.isBlank()) return true
            return stateLabel == expectedLocationLabel ||
                stateLabel == activeLocation.shortLabel() ||
                stateLabel == activeLocation.municipalityName
        }
        val effectiveWeatherState = when (weatherUiState) {
            is WeatherUiState.Success ->
                if (weatherUiState.forecast.locationKey == expectedLocationKey) weatherUiState else WeatherUiState.Loading
            is WeatherUiState.Cached ->
                if (weatherUiState.forecast.locationKey == expectedLocationKey) weatherUiState else WeatherUiState.Loading
            is WeatherUiState.Empty ->
                if (matchesLocationLabelOrKey(weatherUiState.locationKey, weatherUiState.locationLabel, allowBlank = false)) {
                    weatherUiState
                } else {
                    WeatherUiState.Loading
                }
            is WeatherUiState.Error ->
                if (matchesLocationLabelOrKey(weatherUiState.locationKey, weatherUiState.locationLabel, allowBlank = true)) {
                    weatherUiState
                } else {
                    WeatherUiState.Loading
                }
            is WeatherUiState.Loading -> weatherUiState
        }

        when (effectiveWeatherState) {
            is WeatherUiState.Loading -> {
                item {
                    WeatherLoadingCard(location = activeLocation)
                }
            }

            is WeatherUiState.Empty -> {
                item {
                    WeatherEmptyCard(
                        locationLabel = effectiveWeatherState.locationLabel,
                        message = effectiveWeatherState.message,
                        onRetry = onRefreshWeather
                    )
                }
            }

            is WeatherUiState.Error -> {
                item {
                    WeatherErrorCard(
                        locationLabel = effectiveWeatherState.locationLabel.ifBlank { activeLocation.hierarchyLine() },
                        message = effectiveWeatherState.message,
                        onRetry = onRefreshWeather
                    )
                }
            }

            is WeatherUiState.Cached -> {
                item {
                    WeatherCacheStatusBanner(
                        cacheAgeMinutes = effectiveWeatherState.cacheAgeMinutes,
                        isExpired = effectiveWeatherState.isExpired,
                        isRefreshing = effectiveWeatherState.isRefreshing,
                        refreshErrorMessage = effectiveWeatherState.refreshErrorMessage,
                        fetchedAtLabel = timeFormatter.format(Date(effectiveWeatherState.forecast.fetchedAtMillis)),
                        onRetry = onRefreshWeather
                    )
                }
                item {
                    CurrentWeatherOverviewCard(
                        forecast = effectiveWeatherState.forecast,
                        activeLocation = activeLocation,
                        sourceLabel = "Caché local Room (origen: ${effectiveWeatherState.forecast.sourceName})",
                        updatedLabel = timeFormatter.format(Date(effectiveWeatherState.forecast.fetchedAtMillis))
                    )
                }
                item {
                    CropAlertProfileFilterCard(
                        selectedProfile = selectedCropProfile,
                        onSelectProfile = onSelectCropProfile
                    )
                }
                item {
                    AgroAlertsSectionHeader(alertCount = effectiveWeatherState.alerts.size)
                }
                items(effectiveWeatherState.alerts, key = { it.id }) { alert ->
                    AgroClimateAlertCard(alert = alert)
                }
                if (effectiveWeatherState.forecast.hourlyForecast.isNotEmpty()) {
                    item {
                        HourlyForecastStripCard(hourlyPoints = effectiveWeatherState.forecast.hourlyForecast.take(24))
                    }
                }
                if (effectiveWeatherState.forecast.dailyForecast.isNotEmpty()) {
                    item {
                        DailySevenDayForecastCard(dailyPoints = effectiveWeatherState.forecast.dailyForecast)
                    }
                    item {
                        WeatherForecastChartsSection(
                            hourlyForecast = effectiveWeatherState.forecast.hourlyForecast,
                            dailyForecast = effectiveWeatherState.forecast.dailyForecast
                        )
                    }
                }
            }

            is WeatherUiState.Success -> {
                item {
                    CurrentWeatherOverviewCard(
                        forecast = effectiveWeatherState.forecast,
                        activeLocation = activeLocation,
                        sourceLabel = "En vivo · ${effectiveWeatherState.forecast.sourceName}",
                        updatedLabel = timeFormatter.format(Date(effectiveWeatherState.forecast.fetchedAtMillis)),
                        isLiveBadge = true
                    )
                }
                item {
                    CropAlertProfileFilterCard(
                        selectedProfile = selectedCropProfile,
                        onSelectProfile = onSelectCropProfile
                    )
                }
                item {
                    AgroAlertsSectionHeader(alertCount = effectiveWeatherState.alerts.size)
                }
                items(effectiveWeatherState.alerts, key = { it.id }) { alert ->
                    AgroClimateAlertCard(alert = alert)
                }
                if (effectiveWeatherState.forecast.hourlyForecast.isNotEmpty()) {
                    item {
                        HourlyForecastStripCard(hourlyPoints = effectiveWeatherState.forecast.hourlyForecast.take(24))
                    }
                }
                if (effectiveWeatherState.forecast.dailyForecast.isNotEmpty()) {
                    item {
                        DailySevenDayForecastCard(dailyPoints = effectiveWeatherState.forecast.dailyForecast)
                    }
                    item {
                        WeatherForecastChartsSection(
                            hourlyForecast = effectiveWeatherState.forecast.hourlyForecast,
                            dailyForecast = effectiveWeatherState.forecast.dailyForecast
                        )
                    }
                }
            }
        }

        // Control de monitoreo en segundo plano (app cerrada)
        item {
            BackgroundNotificationControlsCard(
                locationLabel = activeLocation.municipalityName,
                alertsEnabled = climateAlertsEnabled,
                hasNotificationPermission = hasNotificationPermission,
                lastAlertStatus = lastAlertStatus,
                onToggleAlerts = onToggleClimateAlerts,
                onRequestPermission = onRequestNotificationPermission,
                onTestAlert = onTestClimateAlert
            )
        }

        // =========================================================================
        // BLOQUE 2: CONSULTAR OTRA UBICACIÓN (EXPLORACIÓN MANUAL SIN SOBRESCRIBIR)
        // =========================================================================
        item {
            HorizontalDivider(color = BordeSutil, modifier = Modifier.padding(vertical = 4.dp))
        }

        item {
            BlockSectionHeader(
                icon = Icons.Filled.TravelExplore,
                title = stringResource(R.string.climate_explore_other_title),
                subtitle = "Consulta otro departamento, provincia o municipio de Bolivia sin cambiar tu ubicación activa.",
                accentColor = AzulCieloNasa,
                modifier = Modifier.testTag("climate_explore_section")
            )
        }

        item {
            val useExploreCatalog = exploreSelection != null && territorialCatalog != null &&
                onSelectExploreDepartment != null && onSelectExploreProvince != null

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = BlancoPuro),
                border = BorderStroke(1.2.dp, AzulCieloNasa.copy(alpha = 0.45f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val deptDisplayName = if (useExploreCatalog) exploreSelection!!.selectedDepartment.name else selectedDepartment.nombre
                    val provDisplayName = if (useExploreCatalog) {
                        "${exploreSelection!!.selectedProvince.name} (${exploreSelection.selectedProvince.ecologicalRegion})"
                    } else {
                        "${selectedProvince.nombre} (${selectedProvince.pisoEcologico.displayName})"
                    }

                    // 1. Departamento
                    ExposedDropdownMenuBox(
                        expanded = deptExpanded,
                        onExpandedChange = { deptExpanded = !deptExpanded }
                    ) {
                        OutlinedTextField(
                            value = deptDisplayName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("1. Departamento de Bolivia") },
                            leadingIcon = {
                                Icon(Icons.Filled.Public, contentDescription = null, tint = VerdeBosqueAndino)
                            },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = deptExpanded)
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = AzulCieloNasa,
                                unfocusedBorderColor = VerdeHojaCultivo.copy(alpha = 0.5f),
                                focusedLabelColor = AzulCieloNasa
                            ),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("department_selector")
                        )
                        ExposedDropdownMenu(
                            expanded = deptExpanded,
                            onDismissRequest = { deptExpanded = false }
                        ) {
                            if (useExploreCatalog) {
                                territorialCatalog!!.departments.forEach { dep ->
                                    val provCount = territorialCatalog.provincesByDepartment[dep.id]?.size ?: 0
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "${dep.name} ($provCount provincias)",
                                                fontWeight = if (dep.id == exploreSelection!!.selectedDepartment.id) FontWeight.Bold else FontWeight.Normal,
                                                color = if (dep.id == exploreSelection.selectedDepartment.id) VerdeBosqueAndino else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            deptExpanded = false
                                            onSelectExploreDepartment!!.invoke(dep.id)
                                        },
                                        modifier = Modifier.testTag("dept_option_${dep.id}")
                                    )
                                }
                            } else {
                                BoliviaLocations.departamentos.forEach { dep ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "${dep.nombre} (${dep.provincias.size} provincias)",
                                                fontWeight = if (dep.id == selectedDepartment.id) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            deptExpanded = false
                                            onSelectDepartment(dep.id)
                                        },
                                        modifier = Modifier.testTag("dept_option_${dep.id}")
                                    )
                                }
                            }
                        }
                    }

                    // 2. Provincia
                    ExposedDropdownMenuBox(
                        expanded = provExpanded,
                        onExpandedChange = { provExpanded = !provExpanded }
                    ) {
                        OutlinedTextField(
                            value = provDisplayName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("2. Provincia agrícola") },
                            leadingIcon = {
                                Icon(Icons.Filled.LocationOn, contentDescription = null, tint = TerracotaQuinua)
                            },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = provExpanded)
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = AzulCieloNasa,
                                unfocusedBorderColor = VerdeHojaCultivo.copy(alpha = 0.5f),
                                focusedLabelColor = AzulCieloNasa
                            ),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("province_selector")
                        )
                        ExposedDropdownMenu(
                            expanded = provExpanded,
                            onDismissRequest = { provExpanded = false }
                        ) {
                            if (useExploreCatalog) {
                                exploreSelection!!.availableProvinces.forEach { prov ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "${prov.name} · ${prov.ecologicalRegion}",
                                                fontWeight = if (prov.id == exploreSelection.selectedProvince.id) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            provExpanded = false
                                            onSelectExploreProvince!!.invoke(prov.id)
                                        },
                                        modifier = Modifier.testTag("prov_option_${prov.id}")
                                    )
                                }
                            } else {
                                selectedDepartment.provincias.forEach { prov ->
                                    DropdownMenuItem(
                                        text = {
                                            Text("${prov.nombre} · ${prov.pisoEcologico.displayName}")
                                        },
                                        onClick = {
                                            provExpanded = false
                                            onSelectProvince(prov.id)
                                        },
                                        modifier = Modifier.testTag("prov_option_${prov.id}")
                                    )
                                }
                            }
                        }
                    }

                    // 3. Municipio (cuando se usa el catálogo completo nacional)
                    if (useExploreCatalog) {
                        ExposedDropdownMenuBox(
                            expanded = munExpanded,
                            onExpandedChange = { munExpanded = !munExpanded }
                        ) {
                            OutlinedTextField(
                                value = exploreSelection!!.selectedMunicipality.name,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("3. Municipio") },
                                leadingIcon = {
                                    Icon(Icons.Filled.LocationOn, contentDescription = null, tint = AzulCieloNasa)
                                },
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = munExpanded)
                                },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = AzulCieloNasa,
                                    unfocusedBorderColor = VerdeHojaCultivo.copy(alpha = 0.5f),
                                    focusedLabelColor = AzulCieloNasa
                                ),
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                                    .testTag("explore_municipality_selector")
                            )
                            ExposedDropdownMenu(
                                expanded = munExpanded,
                                onDismissRequest = { munExpanded = false }
                            ) {
                                exploreSelection.availableMunicipalities.forEach { mun ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = mun.name,
                                                fontWeight = if (mun.id == exploreSelection.selectedMunicipality.id) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            munExpanded = false
                                            onSelectExploreMunicipality?.invoke(mun.id)
                                        },
                                        modifier = Modifier.testTag("mun_option_${mun.id}")
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            if (onConsultExploredWeather != null) {
                                onConsultExploredWeather()
                            } else {
                                onRefreshWeather()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AzulCieloNasa),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("consult_other_weather_button")
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.climate_explore_action), maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        if (exploredWeatherState != null && exploredLocation != null) {
            item {
                ExploredWeatherBannerCard(
                    exploredLocation = exploredLocation,
                    onAdoptAsActive = onAdoptExploredLocation,
                    onClear = onClearExploredWeather
                )
            }

            when (exploredWeatherState) {
                is WeatherUiState.Loading -> {
                    item {
                        WeatherLoadingCard(location = exploredLocation)
                    }
                }
                is WeatherUiState.Empty -> {
                    item {
                        WeatherEmptyCard(
                            locationLabel = exploredWeatherState.locationLabel,
                            message = exploredWeatherState.message,
                            onRetry = { onConsultExploredWeather?.invoke() },
                            cardTestTag = "explored_weather_empty_card"
                        )
                    }
                }
                is WeatherUiState.Error -> {
                    item {
                        WeatherErrorCard(
                            locationLabel = exploredWeatherState.locationLabel.ifBlank { exploredLocation.hierarchyLine() },
                            message = exploredWeatherState.message,
                            onRetry = { onConsultExploredWeather?.invoke() }
                        )
                    }
                }
                is WeatherUiState.Cached -> {
                    item {
                        CurrentWeatherOverviewCard(
                            forecast = exploredWeatherState.forecast,
                            activeLocation = exploredLocation,
                            sourceLabel = "Consulta manual · Caché Room",
                            updatedLabel = timeFormatter.format(Date(exploredWeatherState.forecast.fetchedAtMillis)),
                            isLiveBadge = false,
                            cardTestTag = "explored_weather_live_card"
                        )
                    }
                    if (exploredWeatherState.forecast.dailyForecast.isNotEmpty()) {
                        item {
                            DailySevenDayForecastCard(dailyPoints = exploredWeatherState.forecast.dailyForecast)
                        }
                    }
                }
                is WeatherUiState.Success -> {
                    item {
                        CurrentWeatherOverviewCard(
                            forecast = exploredWeatherState.forecast,
                            activeLocation = exploredLocation,
                            sourceLabel = "Consulta manual · En vivo Open-Meteo",
                            updatedLabel = timeFormatter.format(Date(exploredWeatherState.forecast.fetchedAtMillis)),
                            isLiveBadge = true,
                            cardTestTag = "explored_weather_live_card"
                        )
                    }
                    if (exploredWeatherState.forecast.dailyForecast.isNotEmpty()) {
                        item {
                            DailySevenDayForecastCard(dailyPoints = exploredWeatherState.forecast.dailyForecast)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BlockSectionHeader(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(22.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = accentColor,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExploredWeatherBannerCard(
    exploredLocation: AgriculturalLocation,
    onAdoptAsActive: (() -> Unit)?,
    onClear: (() -> Unit)?
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("explored_weather_section"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = AzulCieloSuave),
        border = BorderStroke(1.2.dp, AzulCieloNasa)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ubicación consultada (exploración manual)",
                    style = MaterialTheme.typography.labelLarge,
                    color = AzulCieloNasa,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (onClear != null) {
                    IconButton(
                        onClick = onClear,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Cerrar consulta manual",
                            tint = AzulCieloNasa
                        )
                    }
                }
            }
            Text(
                text = "${exploredLocation.municipalityName} · ${exploredLocation.provinceName}, ${exploredLocation.departmentName}",
                style = MaterialTheme.typography.bodyMedium,
                color = VerdeBosqueAndino,
                fontWeight = FontWeight.SemiBold
            )
            if (onAdoptAsActive != null) {
                OutlinedButton(
                    onClick = onAdoptAsActive,
                    border = BorderStroke(1.2.dp, VerdeBosqueAndino),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("adopt_explored_weather_location_button")
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = VerdeBosqueAndino, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.explore_adopt_active),
                        color = VerdeBosqueAndino,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun WeatherLoadingCard(location: AgriculturalLocation) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("weather_loading_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = BlancoPuro),
        border = BorderStroke(1.2.dp, AzulCieloNasa.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CircularProgressIndicator(
                color = AzulCieloNasa,
                modifier = Modifier.size(32.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Consultando Open-Meteo...",
                    style = MaterialTheme.typography.titleMedium,
                    color = VerdeBosqueAndino,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${location.municipalityName}, ${location.provinceName} (${String.format(Locale.US, "%.4f, %.4f", location.latitude, location.longitude)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun WeatherEmptyCard(
    locationLabel: String,
    message: String,
    onRetry: () -> Unit,
    cardTestTag: String = "weather_empty_card"
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(cardTestTag),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = DoradoSuave),
        border = BorderStroke(1.2.dp, DoradoAltiplano)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.CloudOff, contentDescription = null, tint = Color(0xFF7A4D00))
                Text(
                    text = "Sin pronóstico guardado offline",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFF7A4D00),
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = locationLabel,
                style = MaterialTheme.typography.labelLarge,
                color = VerdeBosqueAndino,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            OutlinedButton(
                onClick = onRetry,
                border = BorderStroke(1.2.dp, VerdeBosqueAndino),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, tint = VerdeBosqueAndino)
                Spacer(Modifier.width(6.dp))
                Text("Intentar consultar Open-Meteo", color = VerdeBosqueAndino)
            }
        }
    }
}

@Composable
private fun WeatherErrorCard(
    locationLabel: String,
    message: String,
    onRetry: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("weather_error_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = UrgenciaRojoFondo),
        border = BorderStroke(1.2.dp, UrgenciaRojo)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = UrgenciaRojo)
                Text(
                    text = "No se pudo obtener el pronóstico",
                    style = MaterialTheme.typography.titleMedium,
                    color = UrgenciaRojo,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = locationLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(containerColor = VerdeBosqueAndino),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("weather_retry_button")
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Reintentar consulta")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeatherCacheStatusBanner(
    cacheAgeMinutes: Long,
    isExpired: Boolean,
    isRefreshing: Boolean,
    refreshErrorMessage: String?,
    fetchedAtLabel: String,
    onRetry: () -> Unit
) {
    val ageText = formatAgeMinutes(cacheAgeMinutes)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("weather_cached_banner"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isExpired) UrgenciaAmbarFondo else DoradoSuave
        ),
        border = BorderStroke(1.2.dp, if (isExpired) UrgenciaAmbar else DoradoAltiplano)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Schedule,
                        contentDescription = null,
                        tint = Color(0xFF7A4D00),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Caché offline ($ageText)",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color(0xFF7A4D00),
                        fontWeight = FontWeight.Bold
                    )
                }
                if (isExpired) {
                    Surface(
                        color = UrgenciaRojo,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("weather_expired_badge")
                    ) {
                        Text(
                            text = "PRONÓSTICO VENCIDO",
                            style = MaterialTheme.typography.labelSmall,
                            color = BlancoPuro,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            Text(
                text = "Última descarga guardada: $fetchedAtLabel",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (isRefreshing) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = AzulCieloNasa,
                    trackColor = BlancoPuro
                )
                Text(
                    text = "Actualizando Open-Meteo en segundo plano...",
                    style = MaterialTheme.typography.labelSmall,
                    color = AzulCieloNasa
                )
            }
            if (!refreshErrorMessage.isNullOrBlank()) {
                Text(
                    text = "Sin actualización reciente: $refreshErrorMessage",
                    style = MaterialTheme.typography.bodySmall,
                    color = UrgenciaRojo
                )
                OutlinedButton(
                    onClick = onRetry,
                    border = BorderStroke(1.dp, VerdeBosqueAndino),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Reintentar conexión", color = VerdeBosqueAndino)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CurrentWeatherOverviewCard(
    forecast: AgriculturalWeatherForecast,
    activeLocation: AgriculturalLocation,
    sourceLabel: String,
    updatedLabel: String,
    isLiveBadge: Boolean = false,
    cardTestTag: String = "weather_live_card"
) {
    val today = forecast.todayForecast()
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(cardTestTag),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = BlancoPuro),
        border = BorderStroke(1.3.dp, AzulCieloNasa.copy(alpha = 0.55f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${activeLocation.departmentName} → Prov. ${activeLocation.provinceName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = AzulCieloNasa,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = activeLocation.municipalityName,
                        style = MaterialTheme.typography.titleLarge,
                        color = VerdeBosqueAndino,
                        fontWeight = FontWeight.Bold
                    )
                    val placeLine = buildList {
                        if (activeLocation.communityName.isNotBlank()) add("Comunidad: ${activeLocation.communityName}")
                        if (activeLocation.parcelaName.isNotBlank()) add(activeLocation.parcelaName)
                    }.joinToString(" · ")
                    if (placeLine.isNotBlank()) {
                        Text(
                            text = placeLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = VerdeHojaCultivo,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                Surface(
                    color = if (isLiveBadge) VerdeMentaSuave else AzulCieloSuave,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (isLiveBadge) "Open-Meteo" else "Caché Room",
                        style = MaterialTheme.typography.labelSmall,
                        color = VerdeBosqueAndino,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Condición actual destacada
            Surface(
                color = AzulCieloSuave,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Thermostat,
                            contentDescription = "Temperatura actual",
                            tint = AzulCieloNasa,
                            modifier = Modifier.size(36.dp)
                        )
                        Column {
                            Text(
                                text = String.format(Locale.US, "%.1f °C", forecast.current.temperatureC),
                                style = MaterialTheme.typography.headlineMedium,
                                color = VerdeBosqueAndino,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Sensación térmica: ${String.format(Locale.US, "%.1f °C", forecast.current.apparentTemperatureC)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = forecast.current.weatherDescription,
                                style = MaterialTheme.typography.labelMedium,
                                color = AzulCieloNasa,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    if (today != null) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = String.format(Locale.US, "Máx %.1f °C", today.tempMaxC),
                                style = MaterialTheme.typography.titleSmall,
                                color = TerracotaQuinua,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = String.format(Locale.US, "Mín %.1f °C", today.tempMinC),
                                style = MaterialTheme.typography.titleSmall,
                                color = AzulCieloNasa,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Métricas clave: Humedad, Precipitación, Viento + Ráfagas
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WeatherMetricBox(
                    icon = Icons.Filled.WaterDrop,
                    label = "Humedad",
                    value = "${forecast.current.relativeHumidityPct}%",
                    subLabel = "Relativa",
                    tint = AzulCieloNasa,
                    modifier = Modifier.weight(1f)
                )
                WeatherMetricBox(
                    icon = Icons.Filled.Umbrella,
                    label = "Lluvia",
                    value = String.format(Locale.US, "%.1f mm", forecast.current.precipitationMm),
                    subLabel = String.format(Locale.US, "Lluvia %.1f mm", forecast.current.rainMm),
                    tint = VerdeHojaCultivo,
                    modifier = Modifier.weight(1f)
                )
                WeatherMetricBox(
                    icon = Icons.Filled.Air,
                    label = "Viento (${forecast.current.windDirectionCardinal})",
                    value = String.format(Locale.US, "%.0f km/h", forecast.current.windSpeedKmh),
                    subLabel = String.format(Locale.US, "Ráfagas %.0f km/h", forecast.current.windGustsKmh),
                    tint = VerdeBosqueAndino,
                    modifier = Modifier.weight(1f)
                )
            }

            // Amanecer, anochecer, coordenadas y metadatos
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (today != null) {
                    SmallMetaPill(
                        icon = Icons.Filled.WbSunny,
                        text = "Amanecer ${today.sunriseIso}"
                    )
                    SmallMetaPill(
                        icon = Icons.Filled.WbTwilight,
                        text = "Anochecer ${today.sunsetIso}"
                    )
                }
                SmallMetaPill(
                    icon = Icons.Filled.LocationOn,
                    text = String.format(Locale.US, "%.4f°, %.4f°", forecast.queriedLatitude, forecast.queriedLongitude)
                )
            }

            Surface(
                color = FondoTierraClara,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, BordeSutil),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Fuente: $sourceLabel · Zona horaria: ${forecast.timezone}",
                        style = MaterialTheme.typography.labelSmall,
                        color = VerdeBosqueAndino,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Última actualización: $updatedLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun WeatherMetricBox(
    icon: ImageVector,
    label: String,
    value: String,
    subLabel: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = FondoTierraClara,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, BordeSutil)
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = tint,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subLabel,
                style = MaterialTheme.typography.labelSmall,
                color = VerdeHojaCultivo,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SmallMetaPill(icon: ImageVector, text: String) {
    Surface(
        color = VerdeMentaSuave.copy(alpha = 0.55f),
        shape = RoundedCornerShape(10.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = VerdeBosqueAndino, modifier = Modifier.size(14.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = VerdeBosqueAndino,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CropAlertProfileFilterCard(
    selectedProfile: CropAlertProfile,
    onSelectProfile: (CropAlertProfile) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Ajustar umbrales agroclimáticos por cultivo:",
            style = MaterialTheme.typography.labelLarge,
            color = VerdeBosqueAndino,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CropAlertProfile.entries.forEach { profile ->
                val selected = profile == selectedProfile
                FilterChip(
                    selected = selected,
                    onClick = { onSelectProfile(profile) },
                    label = { Text(profile.displayName) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = VerdeBosqueAndino,
                        selectedLabelColor = BlancoPuro
                    ),
                    modifier = Modifier.testTag("crop_profile_chip_${profile.name}")
                )
            }
        }
    }
}

@Composable
private fun AgroAlertsSectionHeader(alertCount: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "Alertas Agroclimáticas Calculadas ($alertCount)",
            style = MaterialTheme.typography.titleMedium,
            color = VerdeBosqueAndino,
            fontWeight = FontWeight.Bold
        )
        Surface(
            color = AzulCieloSuave,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, AzulCieloNasa.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Aviso: estas alertas orientativas son generadas por Jark'a Yapu con pronósticos de Open-Meteo; no sustituyen avisos oficiales del SENAMHI ni de Defensa Civil.",
                style = MaterialTheme.typography.bodySmall,
                color = AzulCieloNasa,
                modifier = Modifier.padding(10.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AgroClimateAlertCard(alert: AgroClimateAlert) {
    val bg = when (alert.riskLevel) {
        AgroAlertRiskLevel.CRITICO, AgroAlertRiskLevel.ALTO -> UrgenciaRojoFondo
        AgroAlertRiskLevel.MODERADO -> UrgenciaAmbarFondo
        AgroAlertRiskLevel.BAJO -> UrgenciaVerdeFondo
    }
    val accent = when (alert.riskLevel) {
        AgroAlertRiskLevel.CRITICO, AgroAlertRiskLevel.ALTO -> UrgenciaRojo
        AgroAlertRiskLevel.MODERADO -> UrgenciaAmbar
        AgroAlertRiskLevel.BAJO -> UrgenciaVerde
    }
    val icon = when (alert.type) {
        AgroAlertType.HELADA -> Icons.Filled.AcUnit
        AgroAlertType.VIENTO_FUERTE -> Icons.Filled.Air
        AgroAlertType.LLUVIA -> Icons.Filled.Umbrella
        AgroAlertType.TEMPERATURA_ELEVADA -> Icons.Filled.WbSunny
        AgroAlertType.LABORES_DESFAVORABLES -> Icons.Filled.Warning
        AgroAlertType.DEFICIT_HIDRICO -> Icons.Filled.WaterDrop
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("agro_alert_card_${alert.type.name}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = BlancoPuro),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // FlowRow evita que el título de la alerta se parta en varias líneas verticales junto a UrgencyPill
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(icon, contentDescription = alert.type.displayName, tint = accent)
                    Text(
                        text = alert.type.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = VerdeBosqueAndino,
                        fontWeight = FontWeight.Bold
                    )
                }
                UrgencyPill(urgency = alert.riskLevel.toUrgencyLevel())
            }

            Surface(
                color = bg,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "Riesgo: ${alert.riskLevel.label} · ${alert.dateTimeLabel}",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Ubicación: ${alert.locationLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Variable: ${alert.meteorologicalVariable}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Pronóstico: ${alert.forecastedValue} | Umbral: ${alert.appliedThreshold}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Text(
                text = alert.explanation,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Surface(
                color = VerdeMentaSuave.copy(alpha = 0.55f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Recomendación preventiva: ${alert.preventiveRecommendation}",
                    style = MaterialTheme.typography.bodySmall,
                    color = VerdeBosqueAndino,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(10.dp)
                )
            }

            Text(
                text = alert.sourceClassification,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun HourlyForecastStripCard(hourlyPoints: List<HourlyForecastPoint>) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hourly_forecast_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = BlancoPuro),
        border = BorderStroke(1.2.dp, BordeSutil)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Pronóstico por horas (próximas 24h)",
                style = MaterialTheme.typography.titleMedium,
                color = VerdeBosqueAndino,
                fontWeight = FontWeight.Bold
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(hourlyPoints, key = { it.timeIso }) { point ->
                    Surface(
                        color = FondoTierraClara,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BordeSutil)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = point.hourLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = VerdeBosqueAndino,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = String.format(Locale.US, "%.1f°C", point.temperatureC),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (point.temperatureC <= 1.0) TerracotaQuinua else AzulCieloNasa,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${point.precipitationProbabilityPct}% · ${String.format(Locale.US, "%.1f", point.precipitationMm)}mm",
                                style = MaterialTheme.typography.labelSmall,
                                color = AzulCieloNasa
                            )
                            Text(
                                text = "Viento ${point.windSpeedKmh.toInt()} km/h",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Hum. ${point.relativeHumidityPct}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = VerdeHojaCultivo
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DailySevenDayForecastCard(dailyPoints: List<DailyForecastPoint>) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_forecast_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = BlancoPuro),
        border = BorderStroke(1.2.dp, BordeSutil)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Pronóstico extendido de 7 días",
                style = MaterialTheme.typography.titleMedium,
                color = VerdeBosqueAndino,
                fontWeight = FontWeight.Bold
            )
            dailyPoints.forEach { day ->
                Surface(
                    color = FondoTierraClara,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BordeSutil),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${day.dayLabel} (${day.dateIso})",
                                style = MaterialTheme.typography.titleSmall,
                                color = VerdeBosqueAndino,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = String.format(Locale.US, "%.1f° / %.1f°C", day.tempMinC, day.tempMaxC),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (day.tempMinC <= 1.0) TerracotaQuinua else AzulCieloNasa,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = day.weatherDescription,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "Lluvia: %.1f mm (%d%%)",
                                    day.precipitationSumMm,
                                    day.precipitationProbabilityMaxPct
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = AzulCieloNasa
                            )
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "Viento máx %.0f · Ráf %.0f km/h",
                                    day.windSpeedMaxKmh,
                                    day.windGustsMaxKmh
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Sol: ${day.sunriseIso} – ${day.sunsetIso}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = String.format(Locale.US, "ET0: %.1f mm", day.et0FaoEvapotranspirationMm),
                                style = MaterialTheme.typography.labelSmall,
                                color = VerdeHojaCultivo,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BackgroundNotificationControlsCard(
    locationLabel: String,
    alertsEnabled: Boolean,
    hasNotificationPermission: Boolean,
    lastAlertStatus: String?,
    onToggleAlerts: (Boolean) -> Unit,
    onRequestPermission: () -> Unit,
    onTestAlert: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("climate_alerts_control_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = BlancoPuro),
        border = BorderStroke(1.2.dp, if (alertsEnabled) AzulCieloNasa.copy(alpha = 0.5f) else BordeSutil)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (alertsEnabled) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff,
                        contentDescription = "Notificaciones de clima",
                        tint = if (alertsEnabled) AzulCieloNasa else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column {
                        Text(
                            text = "Notificaciones críticas en segundo plano",
                            style = MaterialTheme.typography.titleSmall,
                            color = VerdeBosqueAndino,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Monitorea heladas y exceso de humedad en $locationLabel incluso con la app cerrada.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = alertsEnabled,
                    onCheckedChange = onToggleAlerts,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = BlancoPuro,
                        checkedTrackColor = VerdeBosqueAndino
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("climate_alerts_switch")
                )
            }

            if (alertsEnabled && !hasNotificationPermission) {
                Button(
                    onClick = onRequestPermission,
                    colors = ButtonDefaults.buttonColors(containerColor = VerdeBosqueAndino),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("request_notification_permission_button")
                ) {
                    Text("Permitir notificaciones en el teléfono")
                }
            }

            if (!lastAlertStatus.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(FondoTierraClara)
                        .padding(10.dp)
                ) {
                    Text(
                        text = lastAlertStatus,
                        style = MaterialTheme.typography.bodySmall,
                        color = VerdeBosqueAndino
                    )
                }
            }

            OutlinedButton(
                onClick = onTestAlert,
                border = BorderStroke(1.2.dp, AzulCieloNasa),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("test_climate_notification_button")
            ) {
                Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = AzulCieloNasa, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Evaluar condiciones y probar notificación", color = AzulCieloNasa, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private fun formatAgeMinutes(minutes: Long): String = when {
    minutes < 1L -> "actualizado hace menos de 1 min"
    minutes < 60L -> "hace $minutes min"
    else -> {
        val hours = minutes / 60L
        val remMin = minutes % 60L
        if (remMin == 0L) "hace ${hours}h" else "hace ${hours}h ${remMin}min"
    }
}
