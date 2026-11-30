package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BoliviaLocations
import com.example.data.DepartamentoBolivia
import com.example.data.LocalAgronomyDataset
import com.example.data.PisoEcologico
import com.example.data.ProvinciaBolivia
import com.example.data.local.JarkaYapuDatabase
import com.example.data.repository.JarkaYapuRepository
import com.example.data.repository.LocationRepository
import com.example.model.AgriculturalLocation
import com.example.model.BoliviaTelemetryUiState
import com.example.model.ConnectivityMode
import com.example.model.CostEntryEntity
import com.example.model.CropType
import com.example.model.Diagnosis
import com.example.model.DiagnosisResult
import com.example.model.Municipality
import com.example.model.MunicipalityClimate
import com.example.model.NasaSoilProfile
import com.example.model.PdfExportState
import com.example.model.ProblemCategory
import com.example.model.SavedDiagnosisEntity
import com.example.model.ScanUiState
import com.example.model.SoilReport
import com.example.model.UrgencyLevel
import com.example.model.WeatherReport
import com.example.network.ClimaBoliviaService
import com.example.network.GeminiVisionService
import com.example.network.NasaSueloService
import com.example.notifications.ClimateAlertScheduler
import com.example.notifications.ClimateCriticalAlertEvaluator
import com.example.notifications.ClimateNotificationHelper
import com.example.pdf.DiagnosisPdfReportGenerator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.abs

class JarkaYapuViewModel(application: Application) : AndroidViewModel(application) {

    private val database = JarkaYapuDatabase.getInstance(application)
    private val geminiVisionService = GeminiVisionService(application)
    private val climaBoliviaService = ClimaBoliviaService()
    private val nasaSueloService = NasaSueloService()
    private val repository = JarkaYapuRepository(
        context = application,
        savedDiagnosisDao = database.savedDiagnosisDao(),
        costEntryDao = database.costEntryDao(),
        weatherReportDao = database.weatherReportDao(),
        soilReportDao = database.soilReportDao(),
        climaBoliviaService = climaBoliviaService,
        nasaSueloService = nasaSueloService
    )

    private val locationRepository = LocationRepository.getInstance(application)

    val activeLocation: StateFlow<AgriculturalLocation> = locationRepository.activeLocation

    val legacyAromaMunicipalityOrNull: StateFlow<Municipality?> = activeLocation
        .map { it.legacyMunicipalityOrNull() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = activeLocation.value.legacyMunicipalityOrNull()
        )

    private val _connectivityMode = MutableStateFlow(repository.getInitialConnectivityMode())
    val connectivityMode: StateFlow<ConnectivityMode> = _connectivityMode.asStateFlow()

    private val _selectedMunicipality = MutableStateFlow(
        activeLocation.value.legacyMunicipalityOrNull() ?: repository.getInitialMunicipality()
    )
    val selectedMunicipality: StateFlow<Municipality> = _selectedMunicipality.asStateFlow()

    private val _diagnosisInputTab = MutableStateFlow(0)
    val diagnosisInputTab: StateFlow<Int> = _diagnosisInputTab.asStateFlow()

    private val _selectedCropFilter = MutableStateFlow<CropType?>(null)
    val selectedCropFilter: StateFlow<CropType?> = _selectedCropFilter.asStateFlow()

    private val _selectedSymptomTag = MutableStateFlow<String?>(null)
    val selectedSymptomTag: StateFlow<String?> = _selectedSymptomTag.asStateFlow()

    val filteredLocalDiagnoses: StateFlow<List<DiagnosisResult>> = combine(
        _selectedCropFilter,
        _selectedSymptomTag
    ) { cropFilter, symptomTag ->
        LocalAgronomyDataset.localPestsAndDiseases.filter { item ->
            val matchesCrop = cropFilter == null || item.cropType == cropFilter
            val matchesSymptom = symptomTag == null || item.symptomFilterTags.contains(symptomTag)
            matchesCrop && matchesSymptom
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LocalAgronomyDataset.localPestsAndDiseases
    )

    private val _activeDiagnosis = MutableStateFlow<DiagnosisResult?>(null)
    val activeDiagnosis: StateFlow<DiagnosisResult?> = _activeDiagnosis.asStateFlow()

    private val _selectedPhotoUri = MutableStateFlow<Uri?>(null)
    val selectedPhotoUri: StateFlow<Uri?> = _selectedPhotoUri.asStateFlow()

    private val _capturedBitmap = MutableStateFlow<Bitmap?>(null)

    private val _isCameraOpen = MutableStateFlow(false)
    val isCameraOpen: StateFlow<Boolean> = _isCameraOpen.asStateFlow()

    private val _farmerNote = MutableStateFlow("")
    val farmerNote: StateFlow<String> = _farmerNote.asStateFlow()

    private val _scanUiState = MutableStateFlow<ScanUiState>(ScanUiState.Idle)
    val scanUiState: StateFlow<ScanUiState> = _scanUiState.asStateFlow()

    val savedDiagnoses: StateFlow<List<SavedDiagnosisEntity>> = repository.savedDiagnoses
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val costEntries: StateFlow<List<CostEntryEntity>> = repository.costEntries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalCostBs: StateFlow<Double> = repository.totalCostBs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    private val _creatorCredit = MutableStateFlow(repository.getCreatorCredit())
    val creatorCredit: StateFlow<String> = _creatorCredit.asStateFlow()

    private val _customLogoPath = MutableStateFlow(repository.getCustomLogoPath())
    val customLogoPath: StateFlow<String?> = _customLogoPath.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _pdfExportState = MutableStateFlow<PdfExportState>(PdfExportState.Idle)
    val pdfExportState: StateFlow<PdfExportState> = _pdfExportState.asStateFlow()

    private val _selectedDepartment = MutableStateFlow(
        BoliviaLocations.findDepartamento(repository.getInitialBoliviaDepartmentId())
    )
    val selectedDepartment: StateFlow<DepartamentoBolivia> = _selectedDepartment.asStateFlow()

    private val _selectedProvince = MutableStateFlow(
        run {
            val dep = _selectedDepartment.value
            val savedProv = BoliviaLocations.findProvincia(repository.getInitialBoliviaProvinceId())
            dep.provincias.firstOrNull { it.id == savedProv.id } ?: dep.provincias.first()
        }
    )
    val selectedProvince: StateFlow<ProvinciaBolivia> = _selectedProvince.asStateFlow()

    private val _boliviaWeatherState = MutableStateFlow<BoliviaTelemetryUiState<WeatherReport>>(
        BoliviaTelemetryUiState.Loading
    )
    val boliviaWeatherState: StateFlow<BoliviaTelemetryUiState<WeatherReport>> =
        _boliviaWeatherState.asStateFlow()

    private val _boliviaSoilState = MutableStateFlow<BoliviaTelemetryUiState<SoilReport>>(
        BoliviaTelemetryUiState.Loading
    )
    val boliviaSoilState: StateFlow<BoliviaTelemetryUiState<SoilReport>> =
        _boliviaSoilState.asStateFlow()

    private val _climateAlertsEnabled = MutableStateFlow(
        ClimateNotificationHelper.isAlertsEnabled(application)
    )
    val climateAlertsEnabled: StateFlow<Boolean> = _climateAlertsEnabled.asStateFlow()

    private val _lastClimateAlertStatus = MutableStateFlow(
        ClimateNotificationHelper.getLastAlertStatusText(application)
    )
    val lastClimateAlertStatus: StateFlow<String?> = _lastClimateAlertStatus.asStateFlow()

    private var telemetryJob: Job? = null
    private var lastSyncedLocationKey: String? = null

    init {
        ClimateNotificationHelper.ensureNotificationChannel(application)
        ClimateAlertScheduler.syncSchedule(application)
        viewModelScope.launch {
            repository.warmUpTelemetryCache()
        }
        viewModelScope.launch {
            locationRepository.ensureInitialized()
            locationRepository.activeLocation.collect { loc ->
                applyActiveLocation(loc)
            }
        }
        refreshBoliviaTelemetry(forceNetwork = false)
    }

    private fun applyActiveLocation(loc: AgriculturalLocation) {
        val dep = BoliviaLocations.findDepartamento(loc.departmentId)
        val baseProv = dep.provincias.firstOrNull { it.id == loc.provinceId }
            ?: dep.provincias.firstOrNull()
        val resolvedProv = if (baseProv != null) {
            baseProv.copy(
                latitud = loc.latitude,
                longitud = loc.longitude,
                altitudMetros = loc.altitudeMeters ?: baseProv.altitudMetros,
                referenciaMunicipal = listOfNotNull(
                    loc.municipalityName.takeIf { it.isNotBlank() },
                    loc.communityName.takeIf { it.isNotBlank() }
                ).joinToString(" · ").ifBlank { baseProv.referenciaMunicipal }
            )
        } else {
            ProvinciaBolivia(
                id = loc.provinceId,
                nombre = loc.provinceName,
                referenciaMunicipal = loc.municipalityName,
                departamentoId = dep.id,
                latitud = loc.latitude,
                longitud = loc.longitude,
                altitudMetros = loc.altitudeMeters ?: 3800,
                pisoEcologico = when {
                    loc.ecologicalRegion?.contains("Llano", ignoreCase = true) == true ||
                        loc.ecologicalRegion?.contains("Chaco", ignoreCase = true) == true ||
                        loc.ecologicalRegion?.contains("Amazon", ignoreCase = true) == true -> PisoEcologico.LLANO_CHACO
                    loc.ecologicalRegion?.contains("Valle", ignoreCase = true) == true ||
                        loc.ecologicalRegion?.contains("Yungas", ignoreCase = true) == true -> PisoEcologico.VALLE
                    else -> PisoEcologico.ALTIPLANO
                }
            )
        }

        loc.legacyMunicipalityOrNull()?.let { legacy ->
            _selectedMunicipality.value = legacy
            repository.saveMunicipality(legacy)
        }

        val currentProv = _selectedProvince.value
        val coordsChanged = abs(currentProv.latitud - resolvedProv.latitud) > 0.0005 ||
            abs(currentProv.longitud - resolvedProv.longitud) > 0.0005 ||
            currentProv.id != resolvedProv.id ||
            _selectedDepartment.value.id != dep.id

        _selectedDepartment.value = dep
        _selectedProvince.value = resolvedProv
        repository.saveBoliviaLocation(dep.id, resolvedProv.id)

        val locationKey = "${loc.departmentId}|${loc.provinceId}|${loc.latitude}|${loc.longitude}"
        if (lastSyncedLocationKey != null && (coordsChanged || lastSyncedLocationKey != locationKey)) {
            lastSyncedLocationKey = locationKey
            refreshBoliviaTelemetry(forceNetwork = false)
        } else if (lastSyncedLocationKey == null) {
            lastSyncedLocationKey = locationKey
        }
    }

    fun toggleConnectivityMode() {
        val next = if (_connectivityMode.value == ConnectivityMode.OFFLINE_CAMPO) {
            ConnectivityMode.ONLINE_NUBE
        } else {
            ConnectivityMode.OFFLINE_CAMPO
        }
        setConnectivityMode(next)
    }

    fun setConnectivityMode(mode: ConnectivityMode) {
        _connectivityMode.value = mode
        repository.saveConnectivityMode(mode)
        if (mode == ConnectivityMode.OFFLINE_CAMPO) {
            _snackbarMessage.value = "Modo Campo Offline activo: diagnóstico, clima y suelos con caché Room."
        } else {
            _snackbarMessage.value = "Modo Nube Online activo: Escáner IA, Open-Meteo y NASA POWER habilitados."
        }
        refreshBoliviaTelemetry(forceNetwork = false)
    }

    fun selectBoliviaDepartment(departmentId: String) {
        val dep = BoliviaLocations.findDepartamento(departmentId)
        val defaultProv = if (dep.id == BoliviaLocations.DEFAULT_DEPARTMENT_ID) {
            dep.provincias.firstOrNull { it.id == BoliviaLocations.DEFAULT_PROVINCE_ID }
                ?: dep.provincias.first()
        } else {
            dep.provincias.first()
        }
        _selectedDepartment.value = dep
        _selectedProvince.value = defaultProv
        repository.saveBoliviaLocation(dep.id, defaultProv.id)
        lastSyncedLocationKey = "${dep.id}|${defaultProv.id}|${defaultProv.latitud}|${defaultProv.longitud}"
        refreshBoliviaTelemetry(forceNetwork = false)
        viewModelScope.launch {
            locationRepository.syncFromDepartmentProvince(dep.id, defaultProv.id)
        }
    }

    fun selectBoliviaProvince(provinceId: String) {
        val dep = _selectedDepartment.value
        val prov = dep.provincias.firstOrNull { it.id == provinceId }
            ?: BoliviaLocations.findProvincia(provinceId).also {
                _selectedDepartment.value = BoliviaLocations.findDepartamentoByProvincia(it.id)
            }
        _selectedProvince.value = prov
        repository.saveBoliviaLocation(_selectedDepartment.value.id, prov.id)
        lastSyncedLocationKey = "${_selectedDepartment.value.id}|${prov.id}|${prov.latitud}|${prov.longitud}"
        refreshBoliviaTelemetry(forceNetwork = false)
        viewModelScope.launch {
            locationRepository.syncFromDepartmentProvince(_selectedDepartment.value.id, prov.id)
        }
    }

    fun activateOfflineSoilAndWeatherFallback() {
        val dep = _selectedDepartment.value
        val prov = _selectedProvince.value
        viewModelScope.launch {
            val cachedWeather = repository.getCachedWeatherReport(prov.id)
                ?: climaBoliviaService.buildOfflineFallbackReport(dep, prov).also {
                    repository.saveWeatherReport(it)
                }
            val cachedSoil = repository.getCachedSoilReport(prov.id)
                ?: nasaSueloService.buildOfflineFallbackReport(dep, prov).also {
                    repository.saveSoilReport(it)
                }
            _boliviaWeatherState.value = BoliviaTelemetryUiState.Success(
                data = cachedWeather,
                sourceBadge = if (cachedWeather.isOfflineFallback) {
                    "Respaldo ${prov.pisoEcologico.displayName} · Room"
                } else {
                    "Room Offline · Última lectura"
                }
            )
            _boliviaSoilState.value = BoliviaTelemetryUiState.Success(
                data = cachedSoil,
                sourceBadge = if (cachedSoil.isOfflineFallback) {
                    "Respaldo ${prov.pisoEcologico.displayName} · Room"
                } else {
                    "Room Offline · Última lectura"
                }
            )
        }
    }

    fun refreshBoliviaTelemetry(forceNetwork: Boolean = true) {
        val dep = _selectedDepartment.value
        val prov = _selectedProvince.value

        val shouldTryNetwork = (forceNetwork || _connectivityMode.value == ConnectivityMode.ONLINE_NUBE) &&
            hasActiveNetworkConnection()

        val offlineReason = when {
            _connectivityMode.value == ConnectivityMode.OFFLINE_CAMPO ->
                "Modo Campo Offline activo"
            !hasActiveNetworkConnection() ->
                "Sin conexión a internet"
            else -> null
        }
        val offlineNotice = if (forceNetwork && !shouldTryNetwork && offlineReason != null) {
            "$offlineReason: mostrando datos locales de Room."
        } else {
            null
        }

        // Carga instantánea desde caché L1 en memoria antes incluso de consultar Room/red
        repository.getMemoryCachedWeather(prov.id)?.let { memWeather ->
            _boliviaWeatherState.value = BoliviaTelemetryUiState.Success(
                data = memWeather,
                sourceBadge = if (shouldTryNetwork) "Caché local · Guardado" else "Room Offline · Guardado",
                networkWarning = offlineNotice,
                isRefreshing = shouldTryNetwork
            )
        }
        repository.getMemoryCachedSoil(prov.id)?.let { memSoil ->
            _boliviaSoilState.value = BoliviaTelemetryUiState.Success(
                data = memSoil,
                sourceBadge = if (shouldTryNetwork) "Caché local · Guardado" else "Room Offline · Guardado",
                networkWarning = offlineNotice,
                isRefreshing = shouldTryNetwork
            )
        }

        telemetryJob?.cancel()
        telemetryJob = viewModelScope.launch {
            launch {
                repository.streamWeatherReport(
                    departamento = dep,
                    provincia = prov,
                    shouldFetchRemote = shouldTryNetwork,
                    offlineNotice = offlineNotice
                ).collect { state ->
                    _boliviaWeatherState.value = state
                    if (state is BoliviaTelemetryUiState.Success && !state.isRefreshing) {
                        evaluateCurrentTelemetryForNotification()
                    }
                }
            }

            launch {
                repository.streamSoilReport(
                    departamento = dep,
                    provincia = prov,
                    shouldFetchRemote = shouldTryNetwork,
                    offlineNotice = offlineNotice
                ).collect { state ->
                    _boliviaSoilState.value = state
                    if (state is BoliviaTelemetryUiState.Success && !state.isRefreshing) {
                        evaluateCurrentTelemetryForNotification()
                    }
                }
            }
        }
    }

    fun setClimateAlertsEnabled(enabled: Boolean) {
        val app = getApplication<Application>()
        ClimateNotificationHelper.setAlertsEnabled(app, enabled)
        _climateAlertsEnabled.value = enabled
        ClimateAlertScheduler.syncSchedule(app)
        _snackbarMessage.value = if (enabled) {
            "Alertas climáticas activas en segundo plano (incluso si la app está cerrada)."
        } else {
            "Alertas climáticas automáticas pausadas."
        }
        if (enabled) {
            evaluateCurrentTelemetryForNotification()
        }
    }

    fun onNotificationPermissionResult(granted: Boolean) {
        val app = getApplication<Application>()
        if (granted) {
            ClimateNotificationHelper.ensureNotificationChannel(app)
            ClimateAlertScheduler.syncSchedule(app)
            _snackbarMessage.value = "Permiso de notificaciones concedido para alertas de helada y humedad."
            evaluateCurrentTelemetryForNotification()
        } else {
            _snackbarMessage.value = "Sin permiso de notificaciones no podremos avisarte cuando la app esté cerrada."
        }
    }

    fun evaluateOrTestCriticalAlert() {
        val app = getApplication<Application>()
        val dep = _selectedDepartment.value
        val prov = _selectedProvince.value
        val currentWeather = (_boliviaWeatherState.value as? BoliviaTelemetryUiState.Success)?.data
            ?: climaBoliviaService.buildOfflineFallbackReport(dep, prov)
        val currentSoil = (_boliviaSoilState.value as? BoliviaTelemetryUiState.Success)?.data

        val liveAssessment = ClimateCriticalAlertEvaluator.evaluate(currentWeather, currentSoil)
        val assessment = ClimateCriticalAlertEvaluator.buildSimulationPreviewAssessment(
            weather = currentWeather,
            soil = currentSoil
        )
        val dispatched = ClimateNotificationHelper.showCriticalClimateAlert(
            context = app,
            weather = currentWeather,
            assessment = assessment,
            ignoreCooldown = true
        )
        ClimateAlertScheduler.triggerImmediateCheck(app)
        _lastClimateAlertStatus.value = ClimateNotificationHelper.getLastAlertStatusText(app)
            ?: assessment.shortSummary

        _snackbarMessage.value = when {
            !dispatched ->
                "Activa el permiso de notificaciones en tu teléfono para recibir alertas."
            liveAssessment.isCritical ->
                "Alerta crítica detectada y notificada: ${assessment.title}"
            else ->
                "Notificación de prueba enviada. El servicio sigue vigilando ${prov.nombre}."
        }
    }

    private fun evaluateCurrentTelemetryForNotification() {
        if (!_climateAlertsEnabled.value) return
        val app = getApplication<Application>()
        val weather = (_boliviaWeatherState.value as? BoliviaTelemetryUiState.Success)?.data ?: return
        val soil = (_boliviaSoilState.value as? BoliviaTelemetryUiState.Success)?.data
        val assessment = ClimateCriticalAlertEvaluator.evaluate(weather, soil)
        if (assessment.isCritical) {
            ClimateNotificationHelper.showCriticalClimateAlert(
                context = app,
                weather = weather,
                assessment = assessment,
                ignoreCooldown = false
            )
            _lastClimateAlertStatus.value = ClimateNotificationHelper.getLastAlertStatusText(app)
                ?: assessment.shortSummary
        }
    }

    fun selectMunicipality(municipality: Municipality) {
        _selectedMunicipality.value = municipality
        repository.saveMunicipality(municipality)
        viewModelScope.launch {
            locationRepository.syncFromLegacyMunicipality(municipality)
        }
    }

    fun getClimateOrNull(location: AgriculturalLocation = activeLocation.value): MunicipalityClimate? {
        val legacy = location.legacyMunicipalityOrNull() ?: return null
        return LocalAgronomyDataset.municipalityClimates[legacy]
    }

    fun getSoilProfileOrNull(location: AgriculturalLocation = activeLocation.value): NasaSoilProfile? {
        val legacy = location.legacyMunicipalityOrNull() ?: return null
        return LocalAgronomyDataset.nasaSoilProfiles[legacy]
    }

    fun getCurrentClimate(): MunicipalityClimate {
        val muni = _selectedMunicipality.value
        return LocalAgronomyDataset.municipalityClimates[municipalityKeyOrDefault(muni)]
            ?: LocalAgronomyDataset.municipalityClimates.getValue(Municipality.SICA_SICA)
    }

    fun getClimateFor(municipality: Municipality): MunicipalityClimate {
        return LocalAgronomyDataset.municipalityClimates[municipality]
            ?: LocalAgronomyDataset.municipalityClimates.getValue(Municipality.SICA_SICA)
    }

    fun getSoilProfileFor(municipality: Municipality): NasaSoilProfile {
        return LocalAgronomyDataset.nasaSoilProfiles[municipality]
            ?: LocalAgronomyDataset.nasaSoilProfiles.getValue(Municipality.SICA_SICA)
    }

    private fun municipalityKeyOrDefault(municipality: Municipality): Municipality {
        return if (LocalAgronomyDataset.municipalityClimates.containsKey(municipality)) {
            municipality
        } else {
            Municipality.SICA_SICA
        }
    }

    fun setDiagnosisInputTab(tabIndex: Int) {
        _diagnosisInputTab.value = tabIndex
    }

    fun selectCropFilter(cropType: CropType?) {
        _selectedCropFilter.value = if (_selectedCropFilter.value == cropType) null else cropType
    }

    fun selectSymptomTag(tag: String?) {
        _selectedSymptomTag.value = if (_selectedSymptomTag.value == tag) null else tag
    }

    fun clearLocalFilters() {
        _selectedCropFilter.value = null
        _selectedSymptomTag.value = null
    }

    fun openDiagnosis(diagnosisResult: DiagnosisResult) {
        _activeDiagnosis.value = diagnosisResult
    }

    fun openSavedDiagnosis(entity: SavedDiagnosisEntity) {
        _activeDiagnosis.value = repository.mapEntityToDiagnosisResult(entity)
    }

    fun closeDiagnosisResult() {
        _activeDiagnosis.value = null
    }

    fun openCameraX() {
        _isCameraOpen.value = true
    }

    fun closeCameraX() {
        _isCameraOpen.value = false
    }

    fun onCameraXPhotoCaptured(uri: Uri, bitmap: Bitmap, analyzeImmediately: Boolean) {
        _selectedPhotoUri.value = uri
        _capturedBitmap.value = bitmap
        _isCameraOpen.value = false
        _scanUiState.value = ScanUiState.Idle
        if (analyzeImmediately) {
            analyzeSelectedPhotoWithAi()
        }
    }

    fun setSelectedPhoto(uri: Uri?) {
        _selectedPhotoUri.value = uri
        _capturedBitmap.value = null
        _scanUiState.value = ScanUiState.Idle
    }

    fun updateFarmerNote(note: String) {
        _farmerNote.value = note
    }

    fun analyzeSelectedPhotoWithAi() {
        val photoUri = _selectedPhotoUri.value
        val directBitmap = _capturedBitmap.value
        if (photoUri == null && directBitmap == null) {
            _scanUiState.value = ScanUiState.Error("Primero toma una foto o elige una imagen de tu galería.", canRetry = false)
            return
        }
        if (_connectivityMode.value == ConnectivityMode.OFFLINE_CAMPO) {
            _scanUiState.value = ScanUiState.Error(
                "Estás en Modo Campo Offline. Cambia al Modo Nube Online en la barra superior para usar el Escáner IA.",
                canRetry = false
            )
            return
        }
        if (!hasActiveNetworkConnection()) {
            _scanUiState.value = ScanUiState.Error(
                "Sin señal de datos o Wi-Fi en el teléfono. Puedes usar la pestaña Cultivos Locales (Offline) sin internet.",
                canRetry = true
            )
            return
        }

        viewModelScope.launch {
            _scanUiState.value = ScanUiState.Loading
            try {
                val loc = activeLocation.value
                val legacyMuni = loc.legacyMunicipalityOrNull() ?: _selectedMunicipality.value
                val result = when {
                    directBitmap != null -> {
                        val prompt = geminiVisionService.buildAgronomyPrompt(
                            municipality = legacyMuni,
                            farmerNote = _farmerNote.value,
                            activeLocation = loc
                        )
                        geminiVisionService.diagnoseCropFromBitmap(
                            bitmap = directBitmap,
                            prompt = prompt,
                            photoUri = photoUri?.toString()
                        )
                    }
                    photoUri != null -> {
                        geminiVisionService.analyzeCropPhoto(
                            imageUri = photoUri,
                            municipality = legacyMuni,
                            farmerNote = _farmerNote.value,
                            activeLocation = loc
                        )
                    }
                    else -> throw IllegalStateException("Primero toma una foto o elige una imagen.")
                }
                _scanUiState.value = ScanUiState.Success(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _scanUiState.value = ScanUiState.Error(
                    e.localizedMessage ?: "No se pudo completar el análisis visual IA.",
                    canRetry = true
                )
            }
        }
    }

    fun saveDiagnosisToParcela(
        result: DiagnosisResult,
        parcelaName: String,
        overrideCrossClimateAlert: String? = null
    ) {
        viewModelScope.launch {
            val loc = activeLocation.value
            val muni = loc.legacyMunicipalityOrNull() ?: _selectedMunicipality.value
            val climateAlert = buildCrossClimateAlertForLocation(
                location = loc,
                result = result,
                overrideCrossClimateAlert = overrideCrossClimateAlert
            )
            repository.saveDiagnosisToParcela(
                result = result,
                parcelaName = parcelaName,
                municipality = muni,
                crossClimateAlert = climateAlert,
                activeLocation = loc
            )
            _snackbarMessage.value = "Guardado en Mi Parcela (${loc.municipalityName})."
        }
    }

    fun generatePdfFromResult(
        result: DiagnosisResult,
        overrideCrossClimateAlert: String? = null
    ) {
        val loc = activeLocation.value
        val muni = loc.legacyMunicipalityOrNull() ?: _selectedMunicipality.value
        val climateAlert = buildCrossClimateAlertForLocation(
            location = loc,
            result = result,
            overrideCrossClimateAlert = overrideCrossClimateAlert
        )
        val model = Diagnosis(
            parcelaName = loc.parcelaName.ifBlank { "Parcela ${loc.municipalityName}" },
            municipality = muni,
            cropId = result.cropType.name.lowercase(),
            cropName = result.cropDisplayName,
            pestId = result.id,
            commonName = result.commonName,
            localName = result.localName,
            scientificName = result.scientificName,
            category = result.category,
            urgency = result.urgency,
            observedSymptoms = result.keySymptoms,
            recommendedOrganic = result.organicTreatment.name,
            recommendedChemical = result.chemicalTreatment.activeIngredient,
            crossClimateAlert = climateAlert,
            harvestImpactAlert = result.harvestImpactAlert,
            organicIngredients = result.organicTreatment.ingredients,
            organicSteps = result.organicTreatment.preparationSteps,
            organicApplication = result.organicTreatment.applicationGuide,
            chemicalDosage = result.chemicalTreatment.dosagePer20L,
            chemicalFrequency = result.chemicalTreatment.frequency,
            preHarvestDays = result.chemicalTreatment.preHarvestDays,
            chemicalSafety = result.chemicalTreatment.safetyNote,
            culturalPrevention = result.culturalPrevention,
            referenceResKey = LocalAgronomyDataset.getReferenceResKey(result.cropType),
            photoUri = result.capturedPhotoUri,
            isFromCloudAi = result.isFromCloudAi,
            locationId = loc.id,
            departmentName = loc.departmentName,
            provinceName = loc.provinceName,
            municipalityNameOverride = loc.municipalityName,
            communityName = loc.communityName,
            latitude = loc.latitude,
            longitude = loc.longitude
        )
        generatePdfReport(model)
    }

    private fun buildCrossClimateAlertForLocation(
        location: AgriculturalLocation,
        result: DiagnosisResult,
        overrideCrossClimateAlert: String? = null
    ): String {
        if (!overrideCrossClimateAlert.isNullOrBlank()) {
            return if (result.defaultCrossClimateAlert.isNotBlank()) {
                "$overrideCrossClimateAlert | ${result.defaultCrossClimateAlert}"
            } else {
                overrideCrossClimateAlert
            }
        }
        val localAromaClimate = getClimateOrNull(location)
        if (localAromaClimate != null) {
            return "${localAromaClimate.activeCrossAlertForSpray} ${result.defaultCrossClimateAlert}".trim()
        }
        val weatherReport = (_boliviaWeatherState.value as? BoliviaTelemetryUiState.Success)?.data
        val liveHeadline = weatherReport?.let {
            "${it.provinceName} (${location.municipalityName}): ${it.summaryHeadline}"
        } ?: "Pronóstico ${location.municipalityName} (${location.departmentName}): verifica heladas, lluvia y viento antes de aplicar."
        return "$liveHeadline ${result.defaultCrossClimateAlert}".trim()
    }

    fun deleteSavedDiagnosis(id: Long) {
        viewModelScope.launch {
            repository.deleteSavedDiagnosis(id)
            _snackbarMessage.value = "Registro eliminado del historial de parcela."
        }
    }

    fun addCostEntry(
        parcelaName: String,
        cropName: String,
        diagnosisTitle: String,
        inputName: String,
        inputCostBs: Double,
        laborDays: Double,
        laborDailyRateBs: Double,
        notes: String
    ) {
        viewModelScope.launch {
            repository.addCostEntry(
                parcelaName = parcelaName,
                cropName = cropName,
                diagnosisTitle = diagnosisTitle,
                inputName = inputName,
                inputCostBs = inputCostBs,
                laborDays = laborDays,
                laborDailyRateBs = laborDailyRateBs,
                notes = notes
            )
            val total = inputCostBs + (laborDays * laborDailyRateBs)
            _snackbarMessage.value = "Gasto registrado: Bs ${"%.2f".format(total)} en Cuaderno de Costos."
        }
    }

    fun deleteCostEntry(id: Long) {
        viewModelScope.launch {
            repository.deleteCostEntry(id)
            _snackbarMessage.value = "Gasto eliminado del cuaderno."
        }
    }

    fun updateCreatorCredit(credit: String) {
        val clean = credit.trim().ifBlank { "Jark'a Yapu · Provincia Aroma" }
        _creatorCredit.value = clean
        repository.saveCreatorCredit(clean)
        _snackbarMessage.value = "Identidad y créditos actualizados."
    }

    fun updateCustomLogo(uri: Uri) {
        viewModelScope.launch {
            val savedPath = repository.saveCustomLogoFromUri(uri)
            if (savedPath != null) {
                _customLogoPath.value = savedPath
                _snackbarMessage.value = "Logo personalizado guardado correctamente."
            } else {
                _snackbarMessage.value = "No se pudo cargar la imagen del logo."
            }
        }
    }

    fun resetCustomLogo() {
        repository.clearCustomLogo()
        _customLogoPath.value = null
        _snackbarMessage.value = "Se restauró el emblema oficial de Jark'a Yapu."
    }

    fun generatePdfReport(diagnosis: Diagnosis) {
        if (_pdfExportState.value is PdfExportState.Generating) return
        viewModelScope.launch {
            _pdfExportState.value = PdfExportState.Generating
            try {
                val readyState = DiagnosisPdfReportGenerator.generateDiagnosisPdfReport(
                    context = getApplication(),
                    diagnosis = diagnosis,
                    creatorCredit = _creatorCredit.value,
                    customLogoPath = _customLogoPath.value
                )
                _pdfExportState.value = readyState
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _pdfExportState.value = PdfExportState.Error(
                    e.localizedMessage ?: "No se pudo generar el reporte PDF del diagnóstico."
                )
            }
        }
    }

    fun generatePdfReport(savedEntity: SavedDiagnosisEntity) {
        val municipality = Municipality.entries.firstOrNull {
            it.displayName.equals(savedEntity.municipalityName, ignoreCase = true)
        } ?: _selectedMunicipality.value
        val category = runCatching { ProblemCategory.valueOf(savedEntity.categoryName) }
            .getOrDefault(ProblemCategory.HONGO_ENFERMEDAD)
        val urgency = runCatching { UrgencyLevel.valueOf(savedEntity.urgencyName) }
            .getOrDefault(UrgencyLevel.MEDIO)

        val diagnosis = Diagnosis(
            id = savedEntity.id,
            parcelaName = savedEntity.parcelaName,
            municipality = municipality,
            cropId = savedEntity.cropDisplayName.lowercase(),
            cropName = savedEntity.cropDisplayName,
            pestId = savedEntity.diagnosisCode,
            commonName = savedEntity.commonName,
            localName = savedEntity.localName,
            scientificName = savedEntity.scientificName,
            category = category,
            urgency = urgency,
            observedSymptoms = savedEntity.symptomsJoined.split("||").filter { it.isNotBlank() },
            recommendedOrganic = savedEntity.organicName,
            recommendedChemical = savedEntity.chemicalActive,
            crossClimateAlert = savedEntity.crossClimateAlert,
            harvestImpactAlert = savedEntity.harvestImpactAlert,
            organicIngredients = savedEntity.organicIngredientsJoined.split("||").filter { it.isNotBlank() },
            organicSteps = savedEntity.organicStepsJoined.split("||").filter { it.isNotBlank() },
            organicApplication = savedEntity.organicApplication,
            chemicalDosage = savedEntity.chemicalDosage,
            chemicalFrequency = savedEntity.chemicalFrequency,
            preHarvestDays = savedEntity.chemicalCarenciaDays,
            chemicalSafety = savedEntity.chemicalSafety,
            culturalPrevention = savedEntity.culturalJoined.split("||").filter { it.isNotBlank() },
            referenceResKey = savedEntity.referenceResKey,
            photoUri = savedEntity.photoUri,
            isFromCloudAi = savedEntity.isFromCloudAi,
            createdAtMillis = savedEntity.timestampMillis,
            locationId = savedEntity.locationId,
            departmentName = savedEntity.departmentName,
            provinceName = savedEntity.provinceName,
            municipalityNameOverride = savedEntity.municipalityName,
            communityName = savedEntity.communityName
        )
        generatePdfReport(diagnosis)
    }

    fun saveCurrentPdfToDevice(onRequireSafPicker: (suggestedFileName: String) -> Unit) {
        val ready = _pdfExportState.value as? PdfExportState.Ready ?: return
        viewModelScope.launch {
            val result = DiagnosisPdfReportGenerator.savePdfToDownloads(
                context = getApplication(),
                sourceFilePath = ready.filePath,
                fileName = ready.fileName
            )
            result.onSuccess { savedLabel ->
                if (savedLabel != null) {
                    _snackbarMessage.value = "PDF guardado en el teléfono: $savedLabel"
                } else {
                    onRequireSafPicker(ready.fileName)
                }
            }.onFailure {
                onRequireSafPicker(ready.fileName)
            }
        }
    }

    fun exportCurrentPdfToUri(targetUri: Uri) {
        val ready = _pdfExportState.value as? PdfExportState.Ready ?: return
        viewModelScope.launch {
            val result = DiagnosisPdfReportGenerator.copyPdfToUri(
                context = getApplication(),
                sourceFilePath = ready.filePath,
                targetUri = targetUri
            )
            result.onSuccess {
                _snackbarMessage.value = "Reporte PDF guardado en el teléfono."
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "No se pudo guardar el reporte PDF."
            }
        }
    }

    fun notifyMessage(message: String) {
        _snackbarMessage.value = message
    }

    fun dismissPdfExportDialog() {
        _pdfExportState.value = PdfExportState.Idle
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    private fun hasActiveNetworkConnection(): Boolean {
        val cm = getApplication<Application>().getSystemService(ConnectivityManager::class.java)
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
