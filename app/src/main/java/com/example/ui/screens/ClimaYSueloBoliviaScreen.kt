package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BoliviaLocations
import com.example.data.DepartamentoBolivia
import com.example.data.LocalAgronomyDataset
import com.example.data.PisoEcologico
import com.example.data.ProvinciaBolivia
import com.example.model.AgriculturalLocation
import com.example.model.BoliviaTelemetryUiState
import com.example.model.ConnectivityMode
import com.example.model.Municipality
import com.example.model.SoilReport
import com.example.model.UrgencyLevel
import com.example.model.WeatherReport
import com.example.ui.components.ActiveLocationBanner
import com.example.ui.components.LocalAromaCoverageNotice
import com.example.ui.components.SoilMoistureTrendCard
import com.example.ui.components.TemperatureHumidityTrendCard
import com.example.ui.components.UrgencyPill
import com.example.ui.theme.AzulCieloNasa
import com.example.ui.theme.AzulCieloSuave
import com.example.ui.theme.BlancoPuro
import com.example.ui.theme.BordeSutil
import com.example.ui.theme.DoradoAltiplano
import com.example.ui.theme.DoradoSuave
import com.example.ui.theme.FondoTierraClara
import com.example.ui.theme.TerracotaQuinua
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

enum class BoliviaFocusSection {
    CLIMA,
    SUELOS
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ClimaYSueloBoliviaScreen(
    focusSection: BoliviaFocusSection,
    connectivityMode: ConnectivityMode,
    selectedDepartment: DepartamentoBolivia,
    selectedProvince: ProvinciaBolivia,
    weatherState: BoliviaTelemetryUiState<WeatherReport>,
    soilState: BoliviaTelemetryUiState<SoilReport>,
    selectedAromaMunicipality: Municipality,
    climateAlertsEnabled: Boolean = true,
    hasNotificationPermission: Boolean = true,
    lastAlertStatus: String? = null,
    onSelectDepartment: (String) -> Unit,
    onSelectProvince: (String) -> Unit,
    onSelectAromaMunicipality: (Municipality) -> Unit,
    onRefreshTelemetry: () -> Unit,
    onUseOfflineFallback: () -> Unit,
    onToggleClimateAlerts: (Boolean) -> Unit = {},
    onRequestNotificationPermission: () -> Unit = {},
    onTestClimateAlert: () -> Unit = {},
    activeLocation: AgriculturalLocation? = null,
    onChangeLocation: () -> Unit = {}
) {
    var deptExpanded by remember { mutableStateOf(false) }
    var provExpanded by remember { mutableStateOf(false) }
    var showAromaMunicipalDetails by remember { mutableStateOf(false) }

    val timeFormatter = remember {
        SimpleDateFormat("dd/MM HH:mm", Locale.Builder().setLanguage("es").setRegion("BO").build())
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(FondoTierraClara),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (activeLocation != null) {
            item {
                ActiveLocationBanner(
                    location = activeLocation,
                    onChangeLocation = onChangeLocation
                )
            }
        }

        // Cabecera y selector territorial en cascada para todo Bolivia
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = BlancoPuro),
                border = BorderStroke(1.2.dp, BordeSutil),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (focusSection == BoliviaFocusSection.CLIMA) {
                                    "Climatización y Suelos · Bolivia"
                                } else {
                                    "Conservación de Suelos y Clima · Bolivia"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = VerdeBosqueAndino,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Selecciona Departamento y Provincia (Open-Meteo + NASA POWER con caché Room offline)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = if (connectivityMode == ConnectivityMode.OFFLINE_CAMPO) {
                                DoradoSuave
                            } else {
                                AzulCieloSuave
                            },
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
                                    text = if (connectivityMode == ConnectivityMode.OFFLINE_CAMPO) {
                                        "Room Offline"
                                    } else {
                                        "APIs Activas"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VerdeBosqueAndino,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // 1. Selector de Departamento (9 departamentos)
                    ExposedDropdownMenuBox(
                        expanded = deptExpanded,
                        onExpandedChange = { deptExpanded = !deptExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedDepartment.nombre,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("1. Departamento de Bolivia") },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.Public,
                                    contentDescription = null,
                                    tint = VerdeBosqueAndino
                                )
                            },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = deptExpanded)
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = VerdeBosqueAndino,
                                unfocusedBorderColor = VerdeHojaCultivo.copy(alpha = 0.55f),
                                focusedLabelColor = VerdeBosqueAndino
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
                            BoliviaLocations.departamentos.forEach { dep ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "${dep.nombre} (${dep.provincias.size} provincias)",
                                            fontWeight = if (dep.id == selectedDepartment.id) {
                                                FontWeight.Bold
                                            } else {
                                                FontWeight.Normal
                                            },
                                            color = if (dep.id == selectedDepartment.id) {
                                                VerdeBosqueAndino
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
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

                    // 2. Selector de Provincia en cascada
                    ExposedDropdownMenuBox(
                        expanded = provExpanded,
                        onExpandedChange = { provExpanded = !provExpanded }
                    ) {
                        OutlinedTextField(
                            value = "${selectedProvince.nombre} (${selectedProvince.pisoEcologico.displayName})",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("2. Provincia agrícola") },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.LocationOn,
                                    contentDescription = null,
                                    tint = TerracotaQuinua
                                )
                            },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = provExpanded)
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = VerdeBosqueAndino,
                                unfocusedBorderColor = VerdeHojaCultivo.copy(alpha = 0.55f),
                                focusedLabelColor = VerdeBosqueAndino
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
                            selectedDepartment.provincias.forEach { prov ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = prov.nombre,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (prov.id == selectedProvince.id) {
                                                    VerdeBosqueAndino
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                            Text(
                                                text = "${prov.pisoEcologico.displayName} · ${prov.referenciaMunicipal}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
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

                    // Etiquetas de piso ecológico y coordenadas
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PisoBadge(piso = selectedProvince.pisoEcologico)
                        InfoChip("${selectedProvince.altitudMetros} m s.n.m.")
                        InfoChip(
                            String.format(
                                Locale.US,
                                "Lat %.2f°, Lon %.2f°",
                                selectedProvince.latitud,
                                selectedProvince.longitud
                            )
                        )
                    }

                    Text(
                        text = "Referencia municipal: ${selectedProvince.referenciaMunicipal}",
                        style = MaterialTheme.typography.bodySmall,
                        color = VerdeHojaCultivo,
                        fontWeight = FontWeight.Medium
                    )

                    Button(
                        onClick = onRefreshTelemetry,
                        colors = ButtonDefaults.buttonColors(containerColor = VerdeBosqueAndino),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("refresh_bolivia_telemetry_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Actualizar datos de Open-Meteo y NASA")
                    }
                }
            }
        }

        // Ordenar primero la sección correspondiente a la pestaña activa
        if (focusSection == BoliviaFocusSection.CLIMA) {
            item {
                BoliviaWeatherSection(
                    province = selectedProvince,
                    state = weatherState,
                    timeFormatter = timeFormatter,
                    onRetry = onRefreshTelemetry,
                    onUseOffline = onUseOfflineFallback
                )
            }
            item {
                ClimateBackgroundAlertsCard(
                    provinceName = selectedProvince.nombre,
                    alertsEnabled = climateAlertsEnabled,
                    hasNotificationPermission = hasNotificationPermission,
                    lastAlertStatus = lastAlertStatus,
                    onToggleAlerts = onToggleClimateAlerts,
                    onRequestPermission = onRequestNotificationPermission,
                    onTestAlert = onTestClimateAlert
                )
            }
            if (selectedProvince.id == BoliviaLocations.DEFAULT_PROVINCE_ID) {
                item {
                    AromaMunicipalQuickSection(
                        selectedMunicipality = selectedAromaMunicipality,
                        activeLocation = activeLocation,
                        expanded = showAromaMunicipalDetails,
                        onToggleExpanded = { showAromaMunicipalDetails = !showAromaMunicipalDetails },
                        onSelectMunicipality = onSelectAromaMunicipality
                    )
                }
            }
            item {
                BoliviaSoilSection(
                    province = selectedProvince,
                    state = soilState,
                    timeFormatter = timeFormatter,
                    onRetry = onRefreshTelemetry,
                    onUseOffline = onUseOfflineFallback
                )
            }
        } else {
            item {
                BoliviaSoilSection(
                    province = selectedProvince,
                    state = soilState,
                    timeFormatter = timeFormatter,
                    onRetry = onRefreshTelemetry,
                    onUseOffline = onUseOfflineFallback
                )
            }
            item {
                BoliviaWeatherSection(
                    province = selectedProvince,
                    state = weatherState,
                    timeFormatter = timeFormatter,
                    onRetry = onRefreshTelemetry,
                    onUseOffline = onUseOfflineFallback
                )
            }
            item {
                ClimateBackgroundAlertsCard(
                    provinceName = selectedProvince.nombre,
                    alertsEnabled = climateAlertsEnabled,
                    hasNotificationPermission = hasNotificationPermission,
                    lastAlertStatus = lastAlertStatus,
                    onToggleAlerts = onToggleClimateAlerts,
                    onRequestPermission = onRequestNotificationPermission,
                    onTestAlert = onTestClimateAlert
                )
            }
            if (selectedProvince.id == BoliviaLocations.DEFAULT_PROVINCE_ID) {
                item {
                    AromaMunicipalQuickSection(
                        selectedMunicipality = selectedAromaMunicipality,
                        activeLocation = activeLocation,
                        expanded = showAromaMunicipalDetails,
                        onToggleExpanded = { showAromaMunicipalDetails = !showAromaMunicipalDetails },
                        onSelectMunicipality = onSelectAromaMunicipality
                    )
                }
            }
        }
    }
}

@Composable
private fun ClimateBackgroundAlertsCard(
    provinceName: String,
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
        border = BorderStroke(
            1.2.dp,
            if (alertsEnabled) AzulCieloNasa.copy(alpha = 0.5f) else BordeSutil
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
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
                        imageVector = if (alertsEnabled) {
                            Icons.Filled.NotificationsActive
                        } else {
                            Icons.Filled.NotificationsOff
                        },
                        contentDescription = "Notificaciones de clima",
                        tint = if (alertsEnabled) AzulCieloNasa else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(
                            text = "Notificaciones críticas (app cerrada)",
                            style = MaterialTheme.typography.titleSmall,
                            color = VerdeBosqueAndino,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Vigila heladas (≤ 1.5 °C) y exceso de humedad (≥ 82% o lluvia fuerte) en $provinceName en segundo plano.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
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
                Surface(
                    color = UrgenciaAmbarFondo,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, DoradoAltiplano),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Permiso de notificaciones pendiente. Habilítalo para recibir alertas aunque la app esté cerrada.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF7A4D00)
                        )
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
                }
            }

            if (!lastAlertStatus.isNullOrBlank()) {
                Surface(
                    color = FondoTierraClara,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, BordeSutil),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = lastAlertStatus,
                        style = MaterialTheme.typography.bodySmall,
                        color = VerdeBosqueAndino,
                        modifier = Modifier.padding(10.dp)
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
                Icon(
                    imageVector = Icons.Filled.NotificationsActive,
                    contentDescription = null,
                    tint = AzulCieloNasa,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Evaluar condiciones y probar notificación",
                    color = AzulCieloNasa,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun BoliviaWeatherSection(
    province: ProvinciaBolivia,
    state: BoliviaTelemetryUiState<WeatherReport>,
    timeFormatter: SimpleDateFormat,
    onRetry: () -> Unit,
    onUseOffline: () -> Unit
) {
    when (state) {
        is BoliviaTelemetryUiState.Loading -> {
            TelemetryLoadingCard(
                title = "Climatización en tiempo real · ${province.nombre}",
                subtitle = "Consultando Open-Meteo para latitud ${province.latitud}, longitud ${province.longitud}...",
                accentColor = AzulCieloNasa
            )
        }
        is BoliviaTelemetryUiState.Error -> {
            TelemetryErrorCard(
                title = "Error al cargar clima de ${province.nombre}",
                message = state.message,
                hasOfflineFallback = state.cachedFallback != null,
                onRetry = onRetry,
                onUseOffline = onUseOffline
            )
        }
        is BoliviaTelemetryUiState.Success -> {
            val report = state.data
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bolivia_weather_card"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = BlancoPuro),
                border = BorderStroke(1.3.dp, AzulCieloNasa.copy(alpha = 0.55f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "CLIMATIZACIÓN · OPEN-METEO",
                                style = MaterialTheme.typography.labelSmall,
                                color = AzulCieloNasa,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${report.provinceName}, ${report.departmentName}",
                                style = MaterialTheme.typography.titleLarge,
                                color = VerdeBosqueAndino,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        UrgencyPill(urgency = report.overallRisk)
                    }

                    SourceTimestampRow(
                        badgeText = state.sourceBadge,
                        timestamp = timeFormatter.format(Date(report.timestamp)),
                        badgeColor = if (report.isOfflineFallback) DoradoSuave else AzulCieloSuave,
                        textColor = if (report.isOfflineFallback) Color(0xFF7A4D00) else AzulCieloNasa
                    )

                    if (state.isRefreshing) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("weather_background_refresh_indicator"),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = AzulCieloNasa,
                                trackColor = AzulCieloSuave
                            )
                            Text(
                                text = "Actualizando Open-Meteo en segundo plano...",
                                style = MaterialTheme.typography.labelSmall,
                                color = AzulCieloNasa
                            )
                        }
                    }

                    if (!state.networkWarning.isNullOrBlank()) {
                        WarningNoticeBanner(text = state.networkWarning)
                    }

                    // Temperatura principal + Rango Mín/Máx
                    Surface(
                        color = AzulCieloSuave,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Thermostat,
                                    contentDescription = "Temperatura actual",
                                    tint = AzulCieloNasa,
                                    modifier = Modifier.size(34.dp)
                                )
                                Column {
                                    Text(
                                        text = "${String.format(Locale.US, "%.1f", report.currentTempC)} °C",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = VerdeBosqueAndino,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Temperatura actual",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Mín: ${String.format(Locale.US, "%.1f", report.minTempC)} °C",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (report.minTempC <= 2.0) TerracotaQuinua else AzulCieloNasa,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Máx: ${String.format(Locale.US, "%.1f", report.maxTempC)} °C",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = VerdeBosqueAndino,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Humedad, Precipitación y Viento
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricTile(
                            icon = Icons.Filled.WaterDrop,
                            label = "Humedad",
                            value = "${report.humidityPct}%",
                            tint = AzulCieloNasa,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            icon = Icons.Filled.AcUnit,
                            label = "Lluvia",
                            value = "${String.format(Locale.US, "%.1f", report.precipitationMm)} mm",
                            tint = VerdeHojaCultivo,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            icon = Icons.Filled.Air,
                            label = "Viento",
                            value = "${String.format(Locale.US, "%.0f", report.windSpeedKmh)} km/h",
                            tint = VerdeBosqueAndino,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Tendencia últimos 7 días: Temperatura y Humedad
                    val weatherTrend = remember(report) { report.trendPoints() }
                    if (weatherTrend.size >= 2) {
                        TemperatureHumidityTrendCard(points = weatherTrend)
                    }

                    Text(
                        text = "Alertas Agrícolas Automáticas",
                        style = MaterialTheme.typography.titleMedium,
                        color = VerdeBosqueAndino,
                        fontWeight = FontWeight.Bold
                    )

                    report.alerts.forEach { alertText ->
                        val bg = when (report.overallRisk) {
                            UrgencyLevel.ALTO -> UrgenciaRojoFondo
                            UrgencyLevel.MEDIO -> UrgenciaAmbarFondo
                            UrgencyLevel.BAJO -> UrgenciaVerdeFondo
                        }
                        Surface(
                            color = bg,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "• $alertText",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Text(
                        text = "Recomendaciones para Cultivos (${report.pisoEcologico})",
                        style = MaterialTheme.typography.titleMedium,
                        color = VerdeHojaCultivo,
                        fontWeight = FontWeight.Bold
                    )

                    report.cropRecommendations.forEach { rec ->
                        Surface(
                            color = VerdeMentaSuave.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, VerdeHojaCultivo.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Eco,
                                    contentDescription = null,
                                    tint = VerdeBosqueAndino,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = rec,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VerdeBosqueAndino
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BoliviaSoilSection(
    province: ProvinciaBolivia,
    state: BoliviaTelemetryUiState<SoilReport>,
    timeFormatter: SimpleDateFormat,
    onRetry: () -> Unit,
    onUseOffline: () -> Unit
) {
    when (state) {
        is BoliviaTelemetryUiState.Loading -> {
            TelemetryLoadingCard(
                title = "Conservación de Suelos · Satélite NASA POWER",
                subtitle = "Descargando humedad superficial, humedad radicular, temperatura del suelo y radiación solar...",
                accentColor = VerdeHojaCultivo
            )
        }
        is BoliviaTelemetryUiState.Error -> {
            TelemetryErrorCard(
                title = "Error al consultar NASA POWER para ${province.nombre}",
                message = state.message,
                hasOfflineFallback = state.cachedFallback != null,
                onRetry = onRetry,
                onUseOffline = onUseOffline
            )
        }
        is BoliviaTelemetryUiState.Success -> {
            val report = state.data
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bolivia_soil_card"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = BlancoPuro),
                border = BorderStroke(1.3.dp, VerdeHojaCultivo.copy(alpha = 0.55f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SatelliteAlt,
                                    contentDescription = null,
                                    tint = AzulCieloNasa,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "CONSERVACIÓN DE SUELOS · NASA POWER",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VerdeHojaCultivo,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "${report.provinceName} · ${report.pisoEcologico}",
                                style = MaterialTheme.typography.titleLarge,
                                color = VerdeBosqueAndino,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        UrgencyPill(urgency = report.riskLevel)
                    }

                    SourceTimestampRow(
                        badgeText = "${state.sourceBadge} · Obs: ${report.observationDate}",
                        timestamp = timeFormatter.format(Date(report.timestamp)),
                        badgeColor = if (report.isOfflineFallback) DoradoSuave else VerdeMentaSuave,
                        textColor = VerdeBosqueAndino
                    )

                    if (state.isRefreshing) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("soil_background_refresh_indicator"),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = VerdeHojaCultivo,
                                trackColor = VerdeMentaSuave
                            )
                            Text(
                                text = "Actualizando NASA POWER en segundo plano...",
                                style = MaterialTheme.typography.labelSmall,
                                color = VerdeHojaCultivo
                            )
                        }
                    }

                    if (!state.networkWarning.isNullOrBlank()) {
                        WarningNoticeBanner(text = state.networkWarning)
                    }

                    // Barras de humedad GWETTOP y GWETROOT
                    Surface(
                        color = FondoTierraClara,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, BordeSutil),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SoilMoistureBar(
                                label = "Humedad superficial (GWETTOP)",
                                percentage = report.surfaceMoisturePct,
                                barColor = AzulCieloNasa
                            )
                            SoilMoistureBar(
                                label = "Humedad zona radicular (GWETROOT)",
                                percentage = report.rootZoneMoisturePct,
                                barColor = VerdeHojaCultivo
                            )
                        }
                    }

                    // Temperatura del suelo (TS) y Radiación solar (ALLSKY_SFC_SW_DWN)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricTile(
                            icon = Icons.Filled.Terrain,
                            label = "Temp. suelo (TS)",
                            value = "${String.format(Locale.US, "%.1f", report.soilTempC)} °C",
                            tint = TerracotaQuinua,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            icon = Icons.Filled.WbSunny,
                            label = "Radiación solar",
                            value = "${String.format(Locale.US, "%.1f", report.solarRadiationKwh)} kWh/m²",
                            tint = VerdeBosqueAndino,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Tendencia de humedad y temperatura del suelo (7 días)
                    val soilTrend = remember(report) { report.soilTrendPoints() }
                    if (soilTrend.size >= 2) {
                        SoilMoistureTrendCard(points = soilTrend)
                    }

                    // Diagnóstico del estado del suelo
                    Surface(
                        color = VerdeMentaSuave.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, VerdeHojaCultivo.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = report.soilStatusTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = VerdeBosqueAndino,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = report.soilDiagnosisSummary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.Spa, contentDescription = null, tint = VerdeHojaCultivo)
                        Text(
                            text = "Plan de Conservación (${report.pisoEcologico})",
                            style = MaterialTheme.typography.titleMedium,
                            color = VerdeBosqueAndino,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    report.conservationPlanSteps.forEachIndexed { index, step ->
                        Surface(
                            color = FondoTierraClara,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, BordeSutil),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${index + 1}. $step",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AromaMunicipalQuickSection(
    selectedMunicipality: Municipality,
    activeLocation: AgriculturalLocation?,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onSelectMunicipality: (Municipality) -> Unit
) {
    val activeLegacy = if (activeLocation != null) {
        activeLocation.legacyMunicipalityOrNull()
    } else {
        selectedMunicipality
    }
    val climate = activeLegacy?.let { LocalAgronomyDataset.municipalityClimates[it] }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DoradoSuave.copy(alpha = 0.45f)),
        border = BorderStroke(1.dp, DoradoAltiplano)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Detalle Municipal Aroma (Sica Sica, Patacamaya, Ayo Ayo, Umala)",
                        style = MaterialTheme.typography.titleSmall,
                        color = VerdeBosqueAndino,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (climate != null && activeLegacy != null) {
                            "Activo: ${activeLegacy.displayName} · ${climate.activeCrossAlertForSpray}"
                        } else {
                            "Municipio activo: ${activeLocation?.municipalityName ?: "Aroma"}. Sin ficha local offline específica; usando Open-Meteo y NASA POWER."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (expanded) 4 else 2
                    )
                }
                TextButton(
                    onClick = onToggleExpanded,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(if (expanded) "Ocultar" else "Ver municipios")
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null
                    )
                }
            }

            if (activeLocation != null && !activeLocation.hasLocalAromaFicha) {
                LocalAromaCoverageNotice(location = activeLocation)
            }

            if (expanded) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Municipality.entries.forEach { muni ->
                        val active = muni == activeLegacy
                        OutlinedButton(
                            onClick = { onSelectMunicipality(muni) },
                            border = BorderStroke(
                                1.2.dp,
                                if (active) VerdeBosqueAndino else BordeSutil
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (active) VerdeBosqueAndino else BlancoPuro,
                                contentColor = if (active) BlancoPuro else VerdeBosqueAndino
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = muni.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PisoBadge(piso: PisoEcologico) {
    val (bg, fg) = when (piso) {
        PisoEcologico.ALTIPLANO -> AzulCieloSuave to AzulCieloNasa
        PisoEcologico.VALLE -> VerdeMentaSuave to VerdeBosqueAndino
        PisoEcologico.LLANO_CHACO -> DoradoSuave to Color(0xFF7A4D00)
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f))
    ) {
        Text(
            text = "Piso: ${piso.displayName}",
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun InfoChip(text: String) {
    Surface(
        color = FondoTierraClara,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, BordeSutil)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun SourceTimestampRow(
    badgeText: String,
    timestamp: String,
    badgeColor: Color,
    textColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(color = badgeColor, shape = RoundedCornerShape(8.dp)) {
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall,
                color = textColor,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
        Text(
            text = timestamp,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun WarningNoticeBanner(text: String) {
    Surface(
        color = UrgenciaAmbarFondo,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, DoradoAltiplano),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF7A4D00),
            modifier = Modifier.padding(10.dp)
        )
    }
}

@Composable
private fun SoilMoistureBar(
    label: String,
    percentage: Int,
    barColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "$percentage%",
                style = MaterialTheme.typography.labelMedium,
                color = barColor,
                fontWeight = FontWeight.Bold
            )
        }
        LinearProgressIndicator(
            progress = { (percentage / 100f).coerceIn(0f, 1f) },
            color = barColor,
            trackColor = BordeSutil,
            modifier = Modifier
                .fillMaxWidth()
                .height(9.dp)
                .clip(RoundedCornerShape(5.dp))
        )
    }
}

@Composable
private fun MetricTile(
    icon: ImageVector,
    label: String,
    value: String,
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
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = tint,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TelemetryLoadingCard(
    title: String,
    subtitle: String,
    accentColor: Color
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = BlancoPuro),
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CircularProgressIndicator(
                color = accentColor,
                modifier = Modifier.size(28.dp),
                strokeWidth = 3.dp
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = VerdeBosqueAndino,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TelemetryErrorCard(
    title: String,
    message: String,
    hasOfflineFallback: Boolean,
    onRetry: () -> Unit,
    onUseOffline: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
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
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = UrgenciaRojo,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(containerColor = UrgenciaRojo),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Reintentar")
                }
                if (hasOfflineFallback) {
                    OutlinedButton(
                        onClick = onUseOffline,
                        border = BorderStroke(1.2.dp, VerdeBosqueAndino),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Ver respaldo offline", color = VerdeBosqueAndino)
                    }
                }
            }
        }
    }
}
