package com.example.viewmodel

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BoliviaLocations
import com.example.data.preferences.AppPreferencesRepository
import com.example.data.repository.LocationRepository
import com.example.location.DeviceLocationService
import com.example.model.AgriculturalLocation
import com.example.model.AutoLocationStatus
import com.example.model.BoliviaTerritorialCatalog
import com.example.model.CoordinateSource
import com.example.model.Department
import com.example.model.MunicipalityLocation
import com.example.model.Province
import com.example.model.RuralCommunity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume

data class LocationFormUiState(
    val selectedDepartment: Department,
    val availableProvinces: List<Province>,
    val selectedProvince: Province,
    val availableMunicipalities: List<MunicipalityLocation>,
    val selectedMunicipality: MunicipalityLocation,
    val communitySearchQuery: String = "",
    val selectedCommunity: RuralCommunity? = null,
    val parcelaName: String = "",
    val latitudeInput: String = "",
    val longitudeInput: String = "",
    val altitudeInput: String = "",
    val coordinateSource: CoordinateSource = CoordinateSource.CATALOG_MUNICIPAL,
    val isFavorite: Boolean = false,
    val isGpsLoading: Boolean = false,
    val gpsStatusMessage: String? = null,
    val manualCommunityError: String? = null,
    val statusMessage: String? = null,
    val editingLocationId: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class LocationViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = LocationRepository.getInstance(application)
    private val preferencesRepository = AppPreferencesRepository.getInstance(application)
    val catalog: BoliviaTerritorialCatalog = repository.catalog

    val activeLocation: StateFlow<AgriculturalLocation> = repository.activeLocation
    val autoLocationStatus: StateFlow<AutoLocationStatus> = repository.autoLocationStatus
    val hasPromptedAutoLocation: StateFlow<Boolean?> = preferencesRepository.autoLocationPromptedOnceFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val savedLocations: StateFlow<List<AgriculturalLocation>> = repository.savedLocations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _formState = MutableStateFlow(buildFormStateFromLocation(activeLocation.value))
    val formState: StateFlow<LocationFormUiState> = _formState.asStateFlow()

    val filteredCommunities: StateFlow<List<RuralCommunity>> = _formState
        .map { it.selectedMunicipality.id to it.communitySearchQuery }
        .distinctUntilChanged()
        .flatMapLatest { (munId, query) ->
            repository.observeCommunities(munId, query)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = catalog.communitiesByMunicipality[_formState.value.selectedMunicipality.id].orEmpty()
        )

    private var activeGpsCancellation: CancellationSignal? = null

    init {
        viewModelScope.launch {
            val loaded = repository.ensureInitialized()
            syncFormWithLocation(loaded)
        }
    }

    fun syncFormWithLocation(location: AgriculturalLocation = activeLocation.value) {
        _formState.value = buildFormStateFromLocation(location)
    }

    fun tryAutoDetectGlobalLocation(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            repository.tryAutoDetectDeviceLocation(forceRefresh = forceRefresh)
        }
    }

    fun markAutoLocationPermissionDenied() {
        repository.markAutoLocationPermissionDenied()
    }

    fun markAutoLocationPrompted() {
        viewModelScope.launch {
            preferencesRepository.markAutoLocationPrompted()
        }
    }

    fun onSelectDepartment(departmentId: String) {
        val dept = catalog.findDepartment(departmentId) ?: return
        val provinces = catalog.provincesByDepartment[dept.id].orEmpty()
        if (provinces.isEmpty()) return

        val nextProvince = if (dept.id == BoliviaLocations.DEFAULT_DEPARTMENT_ID) {
            provinces.firstOrNull { it.id == BoliviaLocations.DEFAULT_PROVINCE_ID } ?: provinces.first()
        } else {
            provinces.first()
        }
        val municipalities = catalog.municipalitiesByProvince[nextProvince.id].orEmpty()
        val nextMun = municipalities.firstOrNull() ?: return

        _formState.update { state ->
            state.copy(
                selectedDepartment = dept,
                availableProvinces = provinces,
                selectedProvince = nextProvince,
                availableMunicipalities = municipalities,
                selectedMunicipality = nextMun,
                communitySearchQuery = "",
                selectedCommunity = null,
                parcelaName = "Parcela ${nextMun.name}",
                latitudeInput = formatCoord(nextMun.latitude),
                longitudeInput = formatCoord(nextMun.longitude),
                altitudeInput = nextMun.altitudeMeters?.toString().orEmpty(),
                coordinateSource = CoordinateSource.CATALOG_MUNICIPAL,
                gpsStatusMessage = null,
                manualCommunityError = null,
                statusMessage = null,
                editingLocationId = null
            )
        }
    }

    fun onSelectProvince(provinceId: String) {
        val currentDept = _formState.value.selectedDepartment
        val provinces = catalog.provincesByDepartment[currentDept.id].orEmpty()
        val nextProvince = provinces.firstOrNull { it.id == provinceId } ?: return
        val municipalities = catalog.municipalitiesByProvince[nextProvince.id].orEmpty()
        val nextMun = municipalities.firstOrNull() ?: return

        _formState.update { state ->
            state.copy(
                selectedProvince = nextProvince,
                availableMunicipalities = municipalities,
                selectedMunicipality = nextMun,
                communitySearchQuery = "",
                selectedCommunity = null,
                parcelaName = "Parcela ${nextMun.name}",
                latitudeInput = formatCoord(nextMun.latitude),
                longitudeInput = formatCoord(nextMun.longitude),
                altitudeInput = nextMun.altitudeMeters?.toString().orEmpty(),
                coordinateSource = CoordinateSource.CATALOG_MUNICIPAL,
                gpsStatusMessage = null,
                manualCommunityError = null,
                statusMessage = null,
                editingLocationId = null
            )
        }
    }

    fun onSelectMunicipality(municipalityId: String) {
        val municipalities = _formState.value.availableMunicipalities
        val nextMun = municipalities.firstOrNull { it.id == municipalityId } ?: return

        _formState.update { state ->
            state.copy(
                selectedMunicipality = nextMun,
                communitySearchQuery = "",
                selectedCommunity = null,
                parcelaName = "Parcela ${nextMun.name}",
                latitudeInput = formatCoord(nextMun.latitude),
                longitudeInput = formatCoord(nextMun.longitude),
                altitudeInput = nextMun.altitudeMeters?.toString().orEmpty(),
                coordinateSource = CoordinateSource.CATALOG_MUNICIPAL,
                gpsStatusMessage = null,
                manualCommunityError = null,
                statusMessage = null,
                editingLocationId = null
            )
        }
    }

    fun onCommunitySearchQueryChange(query: String) {
        _formState.update { it.copy(communitySearchQuery = query, manualCommunityError = null) }
    }

    fun onSelectCommunity(community: RuralCommunity?) {
        val mun = _formState.value.selectedMunicipality
        val hasVerifiedCoords = community?.latitude != null && community.longitude != null
        _formState.update { state ->
            state.copy(
                selectedCommunity = community,
                latitudeInput = formatCoord(community?.latitude ?: mun.latitude),
                longitudeInput = formatCoord(community?.longitude ?: mun.longitude),
                altitudeInput = (community?.altitudeMeters ?: mun.altitudeMeters)?.toString().orEmpty(),
                coordinateSource = if (hasVerifiedCoords) {
                    community!!.coordinateSource
                } else {
                    CoordinateSource.CATALOG_MUNICIPAL
                },
                gpsStatusMessage = if (community != null && !hasVerifiedCoords) {
                    "Comunidad seleccionada sin coordenadas propias verificadas; usando referencia municipal de ${mun.name} o captura tu GPS."
                } else {
                    null
                },
                statusMessage = null
            )
        }
    }

    fun onParcelaNameChange(value: String) {
        _formState.update { it.copy(parcelaName = value, statusMessage = null) }
    }

    fun onLatitudeInputChange(value: String) {
        _formState.update {
            it.copy(
                latitudeInput = value,
                coordinateSource = CoordinateSource.MANUAL_INPUT,
                statusMessage = null
            )
        }
    }

    fun onLongitudeInputChange(value: String) {
        _formState.update {
            it.copy(
                longitudeInput = value,
                coordinateSource = CoordinateSource.MANUAL_INPUT,
                statusMessage = null
            )
        }
    }

    fun onAltitudeInputChange(value: String) {
        _formState.update { it.copy(altitudeInput = value, statusMessage = null) }
    }

    fun onToggleFormFavorite() {
        _formState.update { it.copy(isFavorite = !it.isFavorite) }
    }

    fun registerManualCommunity(
        communityName: String,
        latRaw: String,
        lonRaw: String,
        useCurrentGpsOrManualCoords: Boolean
    ) {
        val cleanName = communityName.trim()
        if (cleanName.isBlank()) {
            _formState.update {
                it.copy(manualCommunityError = "Ingresa el nombre de la comunidad para registrarla.")
            }
            return
        }

        val parsedLat = latRaw.trim().replace(',', '.').toDoubleOrNull()
        val parsedLon = lonRaw.trim().replace(',', '.').toDoubleOrNull()

        if ((latRaw.isNotBlank() && parsedLat == null) || (lonRaw.isNotBlank() && parsedLon == null)) {
            _formState.update {
                it.copy(manualCommunityError = "Las coordenadas ingresadas no tienen formato numérico válido.")
            }
            return
        }
        if (parsedLat != null && (parsedLat < -90.0 || parsedLat > 90.0)) {
            _formState.update {
                it.copy(manualCommunityError = "La latitud debe estar entre -90 y 90 grados.")
            }
            return
        }
        if (parsedLon != null && (parsedLon < -180.0 || parsedLon > 180.0)) {
            _formState.update {
                it.copy(manualCommunityError = "La longitud debe estar entre -180 y 180 grados.")
            }
            return
        }

        val mun = _formState.value.selectedMunicipality
        val alt = _formState.value.altitudeInput.toIntOrNull() ?: mun.altitudeMeters
        val source = if (useCurrentGpsOrManualCoords && _formState.value.coordinateSource == CoordinateSource.GPS_DEVICE) {
            CoordinateSource.GPS_DEVICE
        } else {
            CoordinateSource.MANUAL_INPUT
        }

        viewModelScope.launch {
            val created = repository.registerManualCommunity(
                municipality = mun,
                communityName = cleanName,
                latitude = parsedLat,
                longitude = parsedLon,
                altitudeMeters = alt,
                coordinateSource = source
            )
            _formState.update { state ->
                state.copy(
                    selectedCommunity = created,
                    communitySearchQuery = "",
                    latitudeInput = formatCoord(created.latitude ?: mun.latitude),
                    longitudeInput = formatCoord(created.longitude ?: mun.longitude),
                    altitudeInput = (created.altitudeMeters ?: mun.altitudeMeters)?.toString().orEmpty(),
                    coordinateSource = if (created.latitude != null && created.longitude != null) {
                        created.coordinateSource
                    } else {
                        CoordinateSource.CATALOG_MUNICIPAL
                    },
                    manualCommunityError = null,
                    statusMessage = "Comunidad '${created.name}' registrada localmente para ${mun.name}."
                )
            }
        }
    }

    fun hasLocationPermission(): Boolean {
        val ctx = getApplication<Application>()
        val fine = ContextCompat.checkSelfPermission(
            ctx,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            ctx,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun onLocationPermissionDenied() {
        _formState.update {
            it.copy(
                isGpsLoading = false,
                gpsStatusMessage = "Permiso de ubicación no concedido. Puedes seguir seleccionando Departamento, Provincia, Municipio y Comunidad manualmente sin GPS."
            )
        }
    }

    @Suppress("MissingPermission")
    fun captureDeviceGpsLocation() {
        if (!hasLocationPermission()) {
            onLocationPermissionDenied()
            return
        }

        val ctx = getApplication<Application>()
        val locationManager = ctx.getSystemService(LocationManager::class.java)
        if (locationManager == null) {
            _formState.update {
                it.copy(
                    isGpsLoading = false,
                    gpsStatusMessage = "Servicio de ubicación no disponible en este dispositivo."
                )
            }
            return
        }

        activeGpsCancellation?.cancel()
        val cancelSignal = CancellationSignal()
        activeGpsCancellation = cancelSignal

        _formState.update {
            it.copy(isGpsLoading = true, gpsStatusMessage = "Obteniendo coordenadas GPS del dispositivo...")
        }

        viewModelScope.launch {
            val providers = listOf(
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER
            ).filter { provider ->
                runCatching { locationManager.isProviderEnabled(provider) }.getOrDefault(false)
            }

            var resolved: Location? = null
            for (provider in providers) {
                resolved = withTimeoutOrNull(4_500L) {
                    suspendCancellableCoroutine<Location?> { cont ->
                        runCatching {
                            LocationManagerCompat.getCurrentLocation(
                                locationManager,
                                provider,
                                cancelSignal,
                                ContextCompat.getMainExecutor(ctx)
                            ) { location ->
                                if (cont.isActive) cont.resume(location)
                            }
                        }.onFailure {
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                }
                if (resolved != null) break
            }

            if (resolved == null) {
                resolved = providers.firstNotNullOfOrNull { provider ->
                    runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
                }
            }

            if (resolved != null) {
                _formState.update { state ->
                    state.copy(
                        isGpsLoading = false,
                        latitudeInput = formatCoord(resolved.latitude),
                        longitudeInput = formatCoord(resolved.longitude),
                        altitudeInput = if (resolved.hasAltitude() && resolved.altitude > 0.0) {
                            resolved.altitude.toInt().toString()
                        } else {
                            state.altitudeInput
                        },
                        coordinateSource = CoordinateSource.GPS_DEVICE,
                        gpsStatusMessage = "Coordenadas GPS capturadas correctamente (${formatCoord(resolved.latitude)}°, ${formatCoord(resolved.longitude)}°)."
                    )
                }
            } else {
                _formState.update { state ->
                    state.copy(
                        isGpsLoading = false,
                        gpsStatusMessage = "No se obtuvo señal GPS activa. Manteniendo coordenadas de referencia de ${state.selectedMunicipality.name}."
                    )
                }
            }
        }
    }

    fun saveActiveLocation(onSaved: (AgriculturalLocation) -> Unit = {}) {
        val state = _formState.value
        val mun = state.selectedMunicipality
        val parsedLat = state.latitudeInput.trim().replace(',', '.').toDoubleOrNull()
            ?: state.selectedCommunity?.latitude
            ?: mun.latitude
        val parsedLon = state.longitudeInput.trim().replace(',', '.').toDoubleOrNull()
            ?: state.selectedCommunity?.longitude
            ?: mun.longitude
        val parsedAlt = state.altitudeInput.trim().toIntOrNull()
            ?: state.selectedCommunity?.altitudeMeters
            ?: mun.altitudeMeters
            ?: state.selectedProvince.defaultAltitudeMeters

        if (parsedLat < -90.0 || parsedLat > 90.0 || parsedLon < -180.0 || parsedLon > 180.0) {
            _formState.update {
                it.copy(statusMessage = "Verifica las coordenadas: latitud (-90 a 90) y longitud (-180 a 180).")
            }
            return
        }

        val cleanParcela = state.parcelaName.trim().ifBlank { "Parcela ${mun.name}" }
        val cleanCommunity = state.selectedCommunity?.name.orEmpty()
        val idToUse = state.editingLocationId ?: "loc_${mun.id}_${UUID.randomUUID().toString().take(8)}"

        val target = AgriculturalLocation(
            id = idToUse,
            departmentId = state.selectedDepartment.id,
            departmentName = state.selectedDepartment.name,
            provinceId = state.selectedProvince.id,
            provinceName = state.selectedProvince.name,
            municipalityId = mun.id,
            municipalityName = mun.name,
            communityName = cleanCommunity,
            parcelaName = cleanParcela,
            latitude = parsedLat,
            longitude = parsedLon,
            altitudeMeters = parsedAlt,
            coordinateSource = state.coordinateSource,
            ecologicalRegion = mun.ecologicalRegion ?: state.selectedProvince.ecologicalRegion,
            communityId = state.selectedCommunity?.id,
            isFavorite = state.isFavorite,
            isActive = true,
            updatedAtMillis = System.currentTimeMillis()
        )

        viewModelScope.launch {
            val saved = repository.saveAndActivateLocation(target)
            _formState.update {
                it.copy(
                    editingLocationId = saved.id,
                    parcelaName = saved.parcelaName,
                    statusMessage = "Ubicación guardada y aplicada en toda la app: ${saved.municipalityName}."
                )
            }
            onSaved(saved)
        }
    }

    fun activateSavedLocation(location: AgriculturalLocation, onActivated: (AgriculturalLocation) -> Unit = {}) {
        viewModelScope.launch {
            val activated = repository.activateLocation(location.id) ?: repository.saveAndActivateLocation(location)
            syncFormWithLocation(activated)
            _formState.update {
                it.copy(statusMessage = "Ubicación activa cambiada a ${activated.parcelaName} (${activated.municipalityName}).")
            }
            onActivated(activated)
        }
    }

    fun toggleFavorite(location: AgriculturalLocation) {
        viewModelScope.launch {
            repository.toggleFavorite(location.id, !location.isFavorite)
            if (_formState.value.editingLocationId == location.id) {
                _formState.update { it.copy(isFavorite = !location.isFavorite) }
            }
        }
    }

    fun deleteSavedLocation(locationId: String) {
        viewModelScope.launch {
            repository.deleteSavedLocation(locationId)
            syncFormWithLocation(activeLocation.value)
        }
    }

    fun clearStatusMessage() {
        _formState.update { it.copy(statusMessage = null) }
    }

    private fun buildFormStateFromLocation(location: AgriculturalLocation): LocationFormUiState {
        val dept = catalog.findDepartment(location.departmentId) ?: catalog.departments.first()
        val provinces = catalog.provincesByDepartment[dept.id].orEmpty()
        val prov = provinces.firstOrNull { it.id == location.provinceId } ?: provinces.first()
        val municipalities = catalog.municipalitiesByProvince[prov.id].orEmpty()
        val mun = municipalities.firstOrNull { it.id == location.municipalityId } ?: municipalities.first()
        val communities = catalog.communitiesByMunicipality[mun.id].orEmpty()
        val matchedCommunity = when {
            !location.communityId.isNullOrBlank() ->
                communities.firstOrNull { it.id == location.communityId }
                    ?: if (location.communityName.isNotBlank()) {
                        RuralCommunity(
                            id = location.communityId,
                            municipalityId = mun.id,
                            provinceId = prov.id,
                            departmentId = dept.id,
                            name = location.communityName,
                            latitude = location.latitude,
                            longitude = location.longitude,
                            altitudeMeters = location.altitudeMeters,
                            coordinateSource = location.coordinateSource,
                            isCustomUserRegistered = true
                        )
                    } else null
            location.communityName.isNotBlank() ->
                communities.firstOrNull { it.name.equals(location.communityName, ignoreCase = true) }
            else -> null
        }

        return LocationFormUiState(
            selectedDepartment = dept,
            availableProvinces = provinces,
            selectedProvince = prov,
            availableMunicipalities = municipalities,
            selectedMunicipality = mun,
            selectedCommunity = matchedCommunity,
            parcelaName = location.parcelaName.ifBlank { "Parcela ${mun.name}" },
            latitudeInput = formatCoord(location.latitude),
            longitudeInput = formatCoord(location.longitude),
            altitudeInput = location.altitudeMeters?.toString().orEmpty(),
            coordinateSource = location.coordinateSource,
            isFavorite = location.isFavorite,
            editingLocationId = location.id
        )
    }

    private fun formatCoord(value: Double): String =
        String.format(Locale.US, "%.5f", value)

    override fun onCleared() {
        activeGpsCancellation?.cancel()
        super.onCleared()
    }
}
