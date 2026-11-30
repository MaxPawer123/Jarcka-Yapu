package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AgriculturalLocation
import com.example.model.BoliviaTerritorialCatalog
import com.example.model.CoordinateSource
import com.example.model.RuralCommunity
import com.example.ui.theme.AzulCieloNasa
import com.example.ui.theme.AzulCieloSuave
import com.example.ui.theme.BlancoPuro
import com.example.ui.theme.BordeSutil
import com.example.ui.theme.DoradoAltiplano
import com.example.ui.theme.DoradoSuave
import com.example.ui.theme.FondoTierraClara
import com.example.ui.theme.TerracotaQuinua
import com.example.ui.theme.UrgenciaRojo
import com.example.ui.theme.UrgenciaRojoFondo
import com.example.ui.theme.UrgenciaVerde
import com.example.ui.theme.UrgenciaVerdeFondo
import com.example.ui.theme.VerdeBosqueAndino
import com.example.ui.theme.VerdeHojaCultivo
import com.example.ui.theme.VerdeMentaSuave
import com.example.viewmodel.LocationFormUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LocationSelectionScreen(
    catalog: BoliviaTerritorialCatalog,
    formState: LocationFormUiState,
    filteredCommunities: List<RuralCommunity>,
    savedLocations: List<AgriculturalLocation>,
    activeLocation: AgriculturalLocation,
    hasLocationPermission: () -> Boolean,
    onBack: () -> Unit,
    onSelectDepartment: (String) -> Unit,
    onSelectProvince: (String) -> Unit,
    onSelectMunicipality: (String) -> Unit,
    onCommunitySearchQueryChange: (String) -> Unit,
    onSelectCommunity: (RuralCommunity?) -> Unit,
    onRegisterManualCommunity: (name: String, lat: String, lon: String, useGpsSource: Boolean) -> Unit,
    onParcelaNameChange: (String) -> Unit,
    onLatitudeChange: (String) -> Unit,
    onLongitudeChange: (String) -> Unit,
    onAltitudeChange: (String) -> Unit,
    onToggleFormFavorite: () -> Unit,
    onRequestGpsLocation: () -> Unit,
    onLocationPermissionDenied: () -> Unit,
    onSaveLocation: () -> Unit,
    onActivateSavedLocation: (AgriculturalLocation) -> Unit,
    onToggleSavedFavorite: (AgriculturalLocation) -> Unit,
    onDeleteSavedLocation: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var deptExpanded by remember { mutableStateOf(false) }
    var provExpanded by remember { mutableStateOf(false) }
    var munExpanded by remember { mutableStateOf(false) }

    var showManualCommunityForm by remember { mutableStateOf(false) }
    var manualCommunityName by remember { mutableStateOf("") }
    var manualCommunityLat by remember { mutableStateOf("") }
    var manualCommunityLon by remember { mutableStateOf("") }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            onRequestGpsLocation()
        } else {
            onLocationPermissionDenied()
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = VerdeBosqueAndino,
        unfocusedBorderColor = VerdeHojaCultivo.copy(alpha = 0.55f),
        focusedLabelColor = VerdeBosqueAndino
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(FondoTierraClara),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onBack,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("location_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    Spacer(Modifier.width(6.dp))
                    Text("Volver")
                }
                Surface(
                    color = VerdeMentaSuave,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "Catálogo Offline INE",
                        style = MaterialTheme.typography.labelSmall,
                        color = VerdeBosqueAndino,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Título y ubicación activa actual
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = VerdeBosqueAndino)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.location_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = BlancoPuro,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Activa ahora: ${activeLocation.parcelaName} · ${activeLocation.hierarchyLine()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = VerdeMentaSuave
                    )
                    Text(
                        text = activeLocation.formattedCoordinates(),
                        style = MaterialTheme.typography.labelSmall,
                        color = DoradoAltiplano,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Tarjeta de selectores dependientes: Departamento -> Provincia -> Municipio
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = BlancoPuro),
                border = BorderStroke(1.2.dp, BordeSutil)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "1. Jerarquía territorial (sin GPS obligatorio)",
                        style = MaterialTheme.typography.titleMedium,
                        color = VerdeBosqueAndino,
                        fontWeight = FontWeight.Bold
                    )

                    // Departamento
                    ExposedDropdownMenuBox(
                        expanded = deptExpanded,
                        onExpandedChange = { deptExpanded = !deptExpanded }
                    ) {
                        OutlinedTextField(
                            value = formState.selectedDepartment.name,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Departamento") },
                            leadingIcon = {
                                Icon(Icons.Filled.Public, contentDescription = null, tint = VerdeBosqueAndino)
                            },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = deptExpanded)
                            },
                            colors = fieldColors,
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("loc_department_selector")
                        )
                        ExposedDropdownMenu(
                            expanded = deptExpanded,
                            onDismissRequest = { deptExpanded = false }
                        ) {
                            catalog.departments.forEach { dept ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = dept.name,
                                            fontWeight = if (dept.id == formState.selectedDepartment.id) {
                                                FontWeight.Bold
                                            } else FontWeight.Normal,
                                            color = if (dept.id == formState.selectedDepartment.id) {
                                                VerdeBosqueAndino
                                            } else MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    onClick = {
                                        deptExpanded = false
                                        onSelectDepartment(dept.id)
                                    },
                                    modifier = Modifier.testTag("loc_dept_option_${dept.id}")
                                )
                            }
                        }
                    }

                    // Provincia
                    ExposedDropdownMenuBox(
                        expanded = provExpanded,
                        onExpandedChange = { provExpanded = !provExpanded }
                    ) {
                        OutlinedTextField(
                            value = "${formState.selectedProvince.name} (${formState.selectedProvince.ecologicalRegion})",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Provincia") },
                            leadingIcon = {
                                Icon(Icons.Filled.Map, contentDescription = null, tint = VerdeHojaCultivo)
                            },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = provExpanded)
                            },
                            colors = fieldColors,
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("loc_province_selector")
                        )
                        ExposedDropdownMenu(
                            expanded = provExpanded,
                            onDismissRequest = { provExpanded = false }
                        ) {
                            formState.availableProvinces.forEach { prov ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = prov.name,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (prov.id == formState.selectedProvince.id) {
                                                    VerdeBosqueAndino
                                                } else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "${prov.ecologicalRegion} · Capital: ${prov.capitalName}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    onClick = {
                                        provExpanded = false
                                        onSelectProvince(prov.id)
                                    },
                                    modifier = Modifier.testTag("loc_prov_option_${prov.id}")
                                )
                            }
                        }
                    }

                    // Municipio
                    ExposedDropdownMenuBox(
                        expanded = munExpanded,
                        onExpandedChange = { munExpanded = !munExpanded }
                    ) {
                        OutlinedTextField(
                            value = formState.selectedMunicipality.name,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Municipio") },
                            leadingIcon = {
                                Icon(Icons.Filled.LocationCity, contentDescription = null, tint = TerracotaQuinua)
                            },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = munExpanded)
                            },
                            colors = fieldColors,
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("loc_municipality_selector")
                        )
                        ExposedDropdownMenu(
                            expanded = munExpanded,
                            onDismissRequest = { munExpanded = false }
                        ) {
                            formState.availableMunicipalities.forEach { mun ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = mun.name,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (mun.id == formState.selectedMunicipality.id) {
                                                    VerdeBosqueAndino
                                                } else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = if (mun.legacyMunicipalityOrNull() != null) {
                                                    "Con fichas agronómicas locales Aroma"
                                                } else {
                                                    "Cobertura nacional (Open-Meteo, NASA POWER e IA)"
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    onClick = {
                                        munExpanded = false
                                        onSelectMunicipality(mun.id)
                                    },
                                    modifier = Modifier.testTag("loc_mun_option_${mun.id}")
                                )
                            }
                        }
                    }

                    if (formState.selectedMunicipality.legacyMunicipalityOrNull() == null) {
                        Surface(
                            color = DoradoSuave,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, DoradoAltiplano),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("selection_no_aroma_notice")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    Icons.Filled.Info,
                                    contentDescription = null,
                                    tint = Color(0xFF7A4D00),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${formState.selectedMunicipality.name} no posee fichas offline de los 4 municipios base de Aroma. La app mostrará los datos reales de ${formState.selectedMunicipality.name} (Open-Meteo, NASA POWER y Escáner IA) sin usar información de Sica Sica.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // Tarjeta de Comunidades: buscador + lista + registro manual
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = BlancoPuro),
                border = BorderStroke(1.2.dp, BordeSutil)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "2. Comunidad rural / localidad",
                        style = MaterialTheme.typography.titleMedium,
                        color = VerdeBosqueAndino,
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedTextField(
                        value = formState.communitySearchQuery,
                        onValueChange = onCommunitySearchQueryChange,
                        label = { Text("Buscar comunidad en ${formState.selectedMunicipality.name}") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("community_search_input")
                    )

                    if (filteredCommunities.isEmpty()) {
                        Surface(
                            color = FondoTierraClara,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, BordeSutil),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No hay comunidades verificadas precargadas para esta búsqueda en ${formState.selectedMunicipality.name}. Registra tu comunidad manualmente abajo para guardarla.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            filteredCommunities.forEach { community ->
                                val isSelected = formState.selectedCommunity?.id == community.id
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        onSelectCommunity(if (isSelected) null else community)
                                    },
                                    label = {
                                        val suffix = if (community.isCustomUserRegistered) " (Propia)" else ""
                                        Text("${community.name}$suffix")
                                    },
                                    leadingIcon = if (isSelected) {
                                        {
                                            Icon(
                                                Icons.Filled.CheckCircle,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null,
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VerdeMentaSuave,
                                        selectedLabelColor = VerdeBosqueAndino
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("community_option_${community.id}")
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { showManualCommunityForm = !showManualCommunityForm },
                        border = BorderStroke(1.2.dp, VerdeHojaCultivo),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("toggle_manual_community_button")
                    ) {
                        Icon(
                            Icons.Filled.AddLocationAlt,
                            contentDescription = null,
                            tint = VerdeBosqueAndino,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (showManualCommunityForm) {
                                "Ocultar registro manual"
                            } else {
                                stringResource(R.string.location_manual_community_title)
                            },
                            color = VerdeBosqueAndino
                        )
                    }

                }
            }
        }

        if (showManualCommunityForm) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = BlancoPuro),
                    border = BorderStroke(1.2.dp, VerdeHojaCultivo.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Nueva comunidad en ${formState.selectedMunicipality.name}",
                            style = MaterialTheme.typography.titleSmall,
                            color = VerdeBosqueAndino,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedTextField(
                            value = manualCommunityName,
                            onValueChange = { manualCommunityName = it },
                            label = { Text("Nombre de la comunidad / ayllu / sindicato") },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("manual_community_name_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = manualCommunityLat,
                                onValueChange = { manualCommunityLat = it },
                                label = { Text("Latitud (opcional)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("manual_community_lat_input")
                            )
                            OutlinedTextField(
                                value = manualCommunityLon,
                                onValueChange = { manualCommunityLon = it },
                                label = { Text("Longitud (opcional)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("manual_community_lon_input")
                            )
                        }

                        if (!formState.manualCommunityError.isNullOrBlank()) {
                            Text(
                                text = formState.manualCommunityError,
                                style = MaterialTheme.typography.bodySmall,
                                color = UrgenciaRojo
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    manualCommunityLat = formState.latitudeInput
                                    manualCommunityLon = formState.longitudeInput
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Usar coords actuales", maxLines = 1)
                            }
                            Button(
                                onClick = {
                                    onRegisterManualCommunity(
                                        manualCommunityName,
                                        manualCommunityLat,
                                        manualCommunityLon,
                                        formState.coordinateSource == CoordinateSource.GPS_DEVICE
                                    )
                                    if (manualCommunityName.isNotBlank()) {
                                        manualCommunityName = ""
                                        manualCommunityLat = ""
                                        manualCommunityLon = ""
                                        showManualCommunityForm = false
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = VerdeBosqueAndino),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("save_manual_community_button")
                            ) {
                                Text("Registrar")
                            }
                        }
                    }
                }
            }
        }

        // Tarjeta de Parcela, Coordenadas GPS opcionales y Guardar
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = BlancoPuro),
                border = BorderStroke(1.2.dp, BordeSutil)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "3. Parcela agrícola y coordenadas",
                        style = MaterialTheme.typography.titleMedium,
                        color = VerdeBosqueAndino,
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedTextField(
                        value = formState.parcelaName,
                        onValueChange = onParcelaNameChange,
                        label = { Text("Nombre de la parcela agrícola") },
                        placeholder = { Text("Ej. Parcela Kancha Norte") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("parcela_name_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = formState.latitudeInput,
                            onValueChange = onLatitudeChange,
                            label = { Text("Latitud") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("location_lat_input")
                        )
                        OutlinedTextField(
                            value = formState.longitudeInput,
                            onValueChange = onLongitudeChange,
                            label = { Text("Longitud") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("location_lon_input")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = formState.altitudeInput,
                            onValueChange = onAltitudeChange,
                            label = { Text("Altitud (m s.n.m.)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("location_alt_input")
                        )
                        Surface(
                            color = AzulCieloSuave,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Fuente:\n${formState.coordinateSource.displayLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AzulCieloNasa,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            if (hasLocationPermission()) {
                                onRequestGpsLocation()
                            } else {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        },
                        enabled = !formState.isGpsLoading,
                        border = BorderStroke(1.3.dp, AzulCieloNasa),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("use_gps_location_button")
                    ) {
                        if (formState.isGpsLoading) {
                            CircularProgressIndicator(
                                color = AzulCieloNasa,
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                Icons.Filled.GpsFixed,
                                contentDescription = null,
                                tint = AzulCieloNasa,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.location_use_gps),
                            color = AzulCieloNasa,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (!formState.gpsStatusMessage.isNullOrBlank()) {
                        Surface(
                            color = AzulCieloSuave,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = formState.gpsStatusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = AzulCieloNasa,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = BlancoPuro),
                border = BorderStroke(1.2.dp, BordeSutil)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onToggleFormFavorite,
                            border = BorderStroke(
                                1.2.dp,
                                if (formState.isFavorite) DoradoAltiplano else BordeSutil
                            ),
                            modifier = Modifier
                                .heightIn(min = 52.dp)
                                .testTag("toggle_form_favorite_button")
                        ) {
                            Icon(
                                imageVector = if (formState.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = "Marcar ubicación como favorita",
                                tint = if (formState.isFavorite) DoradoAltiplano else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (formState.isFavorite) "Favorita" else "Favorito",
                                color = VerdeBosqueAndino
                            )
                        }

                        Button(
                            onClick = onSaveLocation,
                            colors = ButtonDefaults.buttonColors(containerColor = VerdeBosqueAndino),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .testTag("save_location_button")
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.location_save),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (!formState.statusMessage.isNullOrBlank()) {
                        Surface(
                            color = UrgenciaVerdeFondo,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, UrgenciaVerde.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = formState.statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = UrgenciaVerde,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }

        // Ubicaciones favoritas o recientes
        item {
            Text(
                text = "Ubicaciones favoritas y recientes (${savedLocations.size})",
                style = MaterialTheme.typography.titleMedium,
                color = VerdeBosqueAndino,
                fontWeight = FontWeight.Bold
            )
        }

        items(savedLocations, key = { it.id }) { loc ->
            val isActive = loc.id == activeLocation.id
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onActivateSavedLocation(loc) }
                    .testTag("saved_location_card_${loc.id}"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isActive) VerdeMentaSuave.copy(alpha = 0.5f) else BlancoPuro
                ),
                border = BorderStroke(
                    1.3.dp,
                    if (isActive) VerdeBosqueAndino else BordeSutil
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = null,
                                tint = if (isActive) VerdeBosqueAndino else TerracotaQuinua,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = loc.parcelaName,
                                style = MaterialTheme.typography.titleSmall,
                                color = VerdeBosqueAndino,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isActive) {
                                Surface(
                                    color = VerdeBosqueAndino,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "Activa",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BlancoPuro,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = loc.hierarchyLine(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = loc.formattedCoordinates(),
                            style = MaterialTheme.typography.labelSmall,
                            color = AzulCieloNasa
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onToggleSavedFavorite(loc) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("fav_location_btn_${loc.id}")
                        ) {
                            Icon(
                                imageVector = if (loc.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = "Alternar favorito",
                                tint = if (loc.isFavorite) DoradoAltiplano else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (savedLocations.size > 1) {
                            IconButton(
                                onClick = { onDeleteSavedLocation(loc.id) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("delete_location_btn_${loc.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = "Eliminar ubicación guardada",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
