package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SatelliteAlt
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BoliviaLocations
import com.example.data.DepartamentoBolivia
import com.example.data.ProvinciaBolivia
import com.example.model.AgriculturalLocation
import com.example.model.ConnectivityMode
import com.example.model.NasaPowerAgroSeries
import com.example.model.NasaPowerPeriod
import com.example.model.ParcelSlopeLevel
import com.example.model.PhenologicalStage
import com.example.model.SoilConsultationContext
import com.example.model.SoilCropOption
import com.example.model.SoilUiState
import com.example.ui.components.ActiveLocationBanner
import com.example.ui.components.NasaPowerEvolutionChartsSection
import com.example.ui.components.NasaPowerTelemetryPanelCard
import com.example.ui.components.SoilConsultationContextCard
import com.example.ui.components.SoilDiagnosisSummaryCard
import com.example.ui.components.SoilRecommendationCard
import com.example.ui.components.SoilScientificLimitationsCard
import com.example.ui.theme.AzulCieloNasa
import com.example.ui.theme.AzulCieloSuave
import com.example.ui.theme.BlancoPuro
import com.example.ui.theme.BordeSutil
import com.example.ui.theme.DoradoSuave
import com.example.ui.theme.FondoTierraClara
import com.example.ui.theme.UrgenciaAmbar
import com.example.ui.theme.UrgenciaAmbarFondo
import com.example.ui.theme.UrgenciaRojo
import com.example.ui.theme.UrgenciaRojoFondo
import com.example.ui.theme.VerdeBosqueAndino
import com.example.ui.theme.VerdeHojaCultivo
import com.example.ui.theme.VerdeMentaSuave
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoilConservationScreen(
    soilUiState: SoilUiState,
    activeLocation: AgriculturalLocation,
    selectedDepartment: DepartamentoBolivia,
    selectedProvince: ProvinciaBolivia,
    selectedPeriod: NasaPowerPeriod,
    consultationContext: SoilConsultationContext,
    connectivityMode: ConnectivityMode,
    openMeteoCrossSummary: String? = null,
    onSelectDepartment: (String) -> Unit,
    onSelectProvince: (String) -> Unit,
    onSelectPeriod: (NasaPowerPeriod) -> Unit,
    onSelectCrop: (SoilCropOption) -> Unit,
    onSelectStage: (PhenologicalStage) -> Unit,
    onSelectSlope: (ParcelSlopeLevel) -> Unit,
    onObservationChange: (String) -> Unit,
    onRefreshSoil: () -> Unit,
    onChangeLocation: () -> Unit
) {
    var deptExpanded by remember { mutableStateOf(false) }
    var provExpanded by remember { mutableStateOf(false) }

    val timeFormatter = remember {
        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.Builder().setLanguage("es").setRegion("BO").build())
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(FondoTierraClara)
            .testTag("soil_screen_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ActiveLocationBanner(
                location = activeLocation,
                onChangeLocation = onChangeLocation
            )
        }

        // Cabecera NASA POWER + Selector territorial + Selector de período (7 / 30 / 90 días)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = BlancoPuro),
                border = BorderStroke(1.2.dp, AzulCieloNasa.copy(alpha = 0.45f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Conservación de Suelos · NASA POWER",
                                style = MaterialTheme.typography.titleLarge,
                                color = AzulCieloNasa,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Series agroclimáticas históricas satelitales para toda Bolivia.",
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
                                    text = if (connectivityMode == ConnectivityMode.OFFLINE_CAMPO) "Modo Campo" else "NASA POWER",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VerdeBosqueAndino,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // 1. Departamento
                    ExposedDropdownMenuBox(
                        expanded = deptExpanded,
                        onExpandedChange = { deptExpanded = !deptExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedDepartment.nombre,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("1. Departamento de Bolivia") },
                            leadingIcon = { Icon(Icons.Filled.Public, contentDescription = null, tint = VerdeBosqueAndino) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = deptExpanded) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = AzulCieloNasa,
                                unfocusedBorderColor = AzulCieloNasa.copy(alpha = 0.5f),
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
                            BoliviaLocations.departamentos.forEach { dep ->
                                DropdownMenuItem(
                                    text = { Text(dep.nombre) },
                                    onClick = {
                                        deptExpanded = false
                                        onSelectDepartment(dep.id)
                                    },
                                    modifier = Modifier.testTag("dept_option_${dep.id}")
                                )
                            }
                        }
                    }

                    // 2. Provincia
                    ExposedDropdownMenuBox(
                        expanded = provExpanded,
                        onExpandedChange = { provExpanded = !provExpanded }
                    ) {
                        OutlinedTextField(
                            value = "${selectedProvince.nombre} · ${selectedProvince.pisoEcologico.displayName}",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("2. Provincia") },
                            leadingIcon = { Icon(Icons.Filled.LocationOn, contentDescription = null, tint = AzulCieloNasa) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = provExpanded) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = AzulCieloNasa,
                                unfocusedBorderColor = AzulCieloNasa.copy(alpha = 0.5f),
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
                            selectedDepartment.provincias.forEach { prov ->
                                DropdownMenuItem(
                                    text = { Text("${prov.nombre} (${prov.referenciaMunicipal})") },
                                    onClick = {
                                        provExpanded = false
                                        onSelectProvince(prov.id)
                                    },
                                    modifier = Modifier.testTag("prov_option_${prov.id}")
                                )
                            }
                        }
                    }

                    // Selector de períodos históricos (7 / 30 / 90 días)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Período histórico satelital (NASA POWER)",
                            style = MaterialTheme.typography.labelMedium,
                            color = VerdeBosqueAndino,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NasaPowerPeriod.entries.forEach { period ->
                                val selected = period == selectedPeriod
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectPeriod(period) },
                                    label = { Text(period.shortLabel) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = AzulCieloNasa,
                                        selectedLabelColor = BlancoPuro
                                    ),
                                    modifier = Modifier.testTag("period_chip_${period.days}")
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onRefreshSoil,
                            colors = ButtonDefaults.buttonColors(containerColor = AzulCieloNasa),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("refresh_nasa_power_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Consultar NASA POWER")
                        }
                        OutlinedButton(
                            onClick = onChangeLocation,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("open_full_location_from_soil_button")
                        ) {
                            Text("Parcela")
                        }
                    }
                }
            }
        }

        // Separación explícita entre pronóstico Open-Meteo e histórico satelital NASA POWER
        if (!openMeteoCrossSummary.isNullOrBlank()) {
            item {
                Surface(
                    color = VerdeMentaSuave.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, VerdeHojaCultivo.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_meteo_vs_nasa_separation_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Filled.WbSunny, contentDescription = null, tint = VerdeBosqueAndino, modifier = Modifier.size(18.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Pronóstico futuro (Open-Meteo) · separado del histórico NASA POWER",
                                style = MaterialTheme.typography.labelSmall,
                                color = VerdeBosqueAndino,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = openMeteoCrossSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        val expectedCellPeriodKey = NasaPowerAgroSeries.buildCellPeriodKey(
            latitude = activeLocation.latitude,
            longitude = activeLocation.longitude,
            periodDays = selectedPeriod.days
        )
        val expectedLocationLabel = activeLocation.hierarchyLine()
        fun matchesSoilLocationAndPeriod(
            stateKey: String,
            stateLocLabel: String,
            statePeriodLabel: String,
            allowBlank: Boolean
        ): Boolean {
            if (stateKey.isNotBlank()) return stateKey == expectedCellPeriodKey
            if (allowBlank && stateLocLabel.isBlank()) return true
            val locMatches = stateLocLabel == expectedLocationLabel ||
                stateLocLabel == activeLocation.shortLabel() ||
                stateLocLabel == activeLocation.municipalityName
            val periodMatches = statePeriodLabel == selectedPeriod.label ||
                statePeriodLabel == selectedPeriod.shortLabel
            return locMatches && periodMatches
        }
        val effectiveSoilState = when (soilUiState) {
            is SoilUiState.Success ->
                if (soilUiState.series.cellPeriodKey == expectedCellPeriodKey &&
                    soilUiState.series.locationId == activeLocation.id
                ) soilUiState else SoilUiState.Loading
            is SoilUiState.Cached ->
                if (soilUiState.series.cellPeriodKey == expectedCellPeriodKey &&
                    soilUiState.series.locationId == activeLocation.id
                ) soilUiState else SoilUiState.Loading
            is SoilUiState.Empty ->
                if (matchesSoilLocationAndPeriod(
                        soilUiState.cellPeriodKey,
                        soilUiState.locationLabel,
                        soilUiState.periodLabel,
                        allowBlank = false
                    )
                ) soilUiState else SoilUiState.Loading
            is SoilUiState.Error ->
                if (matchesSoilLocationAndPeriod(
                        soilUiState.cellPeriodKey,
                        soilUiState.locationLabel,
                        soilUiState.periodLabel,
                        allowBlank = true
                    )
                ) soilUiState else SoilUiState.Loading
            is SoilUiState.Loading -> soilUiState
        }

        when (effectiveSoilState) {
            is SoilUiState.Loading -> {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("nasa_loading_card"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = AzulCieloSuave)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(color = AzulCieloNasa)
                            Text(
                                text = "Consultando serie histórica NASA POWER para ${activeLocation.municipalityName} (${selectedPeriod.shortLabel})...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = AzulCieloNasa,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "Coordenadas %.4f, %.4f · Considerando retardo de publicación satelital.",
                                    activeLocation.latitude,
                                    activeLocation.longitude
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            is SoilUiState.Empty -> {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("nasa_empty_card"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = DoradoSuave),
                        border = BorderStroke(1.2.dp, UrgenciaAmbar.copy(alpha = 0.55f))
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.SatelliteAlt, contentDescription = null, tint = VerdeBosqueAndino)
                                Text(
                                    text = "Sin serie satelital en caché local",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VerdeBosqueAndino,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = effectiveSoilState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Button(
                                onClick = onRefreshSoil,
                                colors = ButtonDefaults.buttonColors(containerColor = AzulCieloNasa),
                                modifier = Modifier.testTag("nasa_empty_retry_button")
                            ) {
                                Text("Intentar consulta NASA POWER")
                            }
                        }
                    }
                }
            }

            is SoilUiState.Error -> {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("nasa_error_card"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = UrgenciaRojoFondo),
                        border = BorderStroke(1.2.dp, UrgenciaRojo.copy(alpha = 0.55f))
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = UrgenciaRojo)
                                Text(
                                    text = "No se pudo obtener NASA POWER",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = UrgenciaRojo,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = effectiveSoilState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (effectiveSoilState.canRetry) {
                                Button(
                                    onClick = onRefreshSoil,
                                    colors = ButtonDefaults.buttonColors(containerColor = AzulCieloNasa),
                                    modifier = Modifier.testTag("nasa_retry_button")
                                ) {
                                    Text("Reintentar NASA POWER")
                                }
                            }
                        }
                    }
                }
            }

            is SoilUiState.Cached -> {
                val series = effectiveSoilState.series
                val diagnosis = effectiveSoilState.diagnosis
                val isCachedState = true
                val cacheAgeMin = effectiveSoilState.cacheAgeMinutes
                val isStale = effectiveSoilState.isStale
                val isRefreshing = effectiveSoilState.isRefreshing
                val refreshErr = effectiveSoilState.refreshErrorMessage

                renderSoilSeriesItems(
                    series = series,
                    diagnosis = diagnosis,
                    isCachedState = isCachedState,
                    cacheAgeMin = cacheAgeMin,
                    isStale = isStale,
                    isRefreshing = isRefreshing,
                    refreshErr = refreshErr,
                    timeFormatter = timeFormatter,
                    connectivityMode = connectivityMode,
                    consultationContext = consultationContext,
                    onSelectCrop = onSelectCrop,
                    onSelectStage = onSelectStage,
                    onSelectSlope = onSelectSlope,
                    onObservationChange = onObservationChange
                )
            }

            is SoilUiState.Success -> {
                renderSoilSeriesItems(
                    series = effectiveSoilState.series,
                    diagnosis = effectiveSoilState.diagnosis,
                    isCachedState = false,
                    cacheAgeMin = effectiveSoilState.cacheAgeMinutes,
                    isStale = false,
                    isRefreshing = effectiveSoilState.isRefreshing,
                    refreshErr = null,
                    timeFormatter = timeFormatter,
                    connectivityMode = connectivityMode,
                    consultationContext = consultationContext,
                    onSelectCrop = onSelectCrop,
                    onSelectStage = onSelectStage,
                    onSelectSlope = onSelectSlope,
                    onObservationChange = onObservationChange
                )
        }
    }
}
}

private fun LazyListScope.renderSoilSeriesItems(
    series: NasaPowerAgroSeries,
    diagnosis: com.example.model.SoilDiagnosisReport,
    isCachedState: Boolean,
    cacheAgeMin: Long,
    isStale: Boolean,
    isRefreshing: Boolean,
    refreshErr: String?,
    timeFormatter: SimpleDateFormat,
    connectivityMode: ConnectivityMode,
    consultationContext: SoilConsultationContext,
    onSelectCrop: (SoilCropOption) -> Unit,
    onSelectStage: (PhenologicalStage) -> Unit,
    onSelectSlope: (ParcelSlopeLevel) -> Unit,
    onObservationChange: (String) -> Unit
) {
    if (isCachedState || isRefreshing || !refreshErr.isNullOrBlank()) {
        item {
            Surface(
                color = if (isStale) UrgenciaAmbarFondo else DoradoSuave,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    1.dp,
                    if (isStale) UrgenciaAmbar.copy(alpha = 0.6f) else BordeSutil
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("nasa_cached_banner")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.History, contentDescription = null, tint = VerdeBosqueAndino, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Serie offline guardada · hace $cacheAgeMin min (${timeFormatter.format(Date(series.fetchedAtMillis))})",
                                style = MaterialTheme.typography.labelSmall,
                                color = VerdeBosqueAndino,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (isStale) {
                            Surface(
                                color = UrgenciaAmbar,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.testTag("nasa_stale_badge")
                            ) {
                                Text(
                                    text = "CACHÉ ANTIGUO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BlancoPuro,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    if (isRefreshing) {
                        LinearProgressIndicator(
                            color = AzulCieloNasa,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (!refreshErr.isNullOrBlank()) {
                        Text(
                            text = "No se pudo actualizar ahora ($refreshErr). Se muestra la última descarga válida.",
                            style = MaterialTheme.typography.bodySmall,
                            color = UrgenciaRojo
                        )
                    }
                }
            }
        }
    }

    item {
        NasaPowerTelemetryPanelCard(
            series = series,
            isOnline = connectivityMode == ConnectivityMode.ONLINE_NUBE
        )
    }

    item {
        NasaPowerEvolutionChartsSection(
            dailyPoints = series.dailyPoints,
            periodDays = series.periodDays
        )
    }

    item {
        SoilConsultationContextCard(
            context = consultationContext,
            onSelectCrop = onSelectCrop,
            onSelectStage = onSelectStage,
            onSelectSlope = onSelectSlope,
            onObservationChange = onObservationChange
        )
    }

    item {
        SoilDiagnosisSummaryCard(diagnosis = diagnosis)
    }

    item {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Filled.Layers, contentDescription = null, tint = VerdeHojaCultivo)
            Text(
                text = "Recomendaciones Prácticas de Conservación",
                style = MaterialTheme.typography.titleMedium,
                color = VerdeBosqueAndino,
                fontWeight = FontWeight.Bold
            )
        }
    }

    items(diagnosis.recommendations) { rec ->
        SoilRecommendationCard(rec = rec)
    }

    item {
        SoilScientificLimitationsCard(warnings = diagnosis.scientificWarnings)
    }
}
