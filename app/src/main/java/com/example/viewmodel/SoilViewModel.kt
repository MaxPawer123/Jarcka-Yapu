package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.JarkaYapuDatabase
import com.example.data.repository.LocationRepository
import com.example.data.repository.NasaPowerRepository
import com.example.domain.SoilConservationEngine
import com.example.model.AgriculturalLocation
import com.example.model.ConnectivityMode
import com.example.model.ExploreLocationSelection
import com.example.model.NasaPowerAgroSeries
import com.example.model.NasaPowerPeriod
import com.example.model.ParcelSlopeLevel
import com.example.model.PhenologicalStage
import com.example.model.SoilConsultationContext
import com.example.model.SoilCropOption
import com.example.model.SoilUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class SoilViewModel(application: Application) : AndroidViewModel(application) {

    private val database = JarkaYapuDatabase.getInstance(application)
    private val locationRepository = LocationRepository.getInstance(application)
    private val conservationEngine = SoilConservationEngine()
    private val nasaPowerRepository = NasaPowerRepository(
        nasaPowerCacheDao = database.nasaPowerCacheDao(),
        conservationEngine = conservationEngine
    )

    val catalog = locationRepository.catalog

    val activeLocation: StateFlow<AgriculturalLocation> = locationRepository.activeLocation

    private val _selectedPeriod = MutableStateFlow(NasaPowerPeriod.DAYS_30)
    val selectedPeriod: StateFlow<NasaPowerPeriod> = _selectedPeriod.asStateFlow()

    private val _consultationContext = MutableStateFlow(SoilConsultationContext())
    val consultationContext: StateFlow<SoilConsultationContext> = _consultationContext.asStateFlow()

    private val _isOnlineAppMode = MutableStateFlow(readInitialOnlineMode(application))
    val isOnlineAppMode: StateFlow<Boolean> = _isOnlineAppMode.asStateFlow()

    private val _soilUiState = MutableStateFlow<SoilUiState>(SoilUiState.Loading)
    val soilUiState: StateFlow<SoilUiState> = _soilUiState.asStateFlow()

    // Bloque 2: Exploración manual de otra ubicación de Bolivia (NO sobrescribe activeLocation)
    private val _exploreSelection = MutableStateFlow(ExploreLocationSelection.initial(catalog))
    val exploreSelection: StateFlow<ExploreLocationSelection> = _exploreSelection.asStateFlow()

    private val _exploredLocation = MutableStateFlow<AgriculturalLocation?>(null)
    val exploredLocation: StateFlow<AgriculturalLocation?> = _exploredLocation.asStateFlow()

    private val _exploredSoilState = MutableStateFlow<SoilUiState?>(null)
    val exploredSoilState: StateFlow<SoilUiState?> = _exploredSoilState.asStateFlow()

    private var exploreJob: Job? = null

    private data class LoadRequest(val seq: Long = 0L, val forceRefresh: Boolean = false)

    private val loadRequest = MutableStateFlow(LoadRequest())
    private var lastConsumedSeq = 0L

    init {
        viewModelScope.launch {
            combine(
                activeLocation,
                _selectedPeriod,
                _isOnlineAppMode,
                loadRequest
            ) { location, period, isOnline, req ->
                Quadruple(location, period, isOnline, req)
            }.collectLatest { (location, period, isOnline, req) ->
                val shouldForce = req.forceRefresh && req.seq != lastConsumedSeq
                lastConsumedSeq = req.seq
                loadSoilSeriesInternal(
                    location = location,
                    period = period,
                    context = _consultationContext.value,
                    isOnline = isOnline,
                    forceRefresh = shouldForce
                )
            }
        }
    }

    fun syncConnectivityMode(mode: ConnectivityMode) {
        val nextOnline = mode == ConnectivityMode.ONLINE_NUBE
        if (_isOnlineAppMode.value != nextOnline) {
            _isOnlineAppMode.value = nextOnline
        }
    }

    fun selectPeriod(period: NasaPowerPeriod) {
        if (_selectedPeriod.value != period) {
            _selectedPeriod.value = period
        }
    }

    fun updateCrop(crop: SoilCropOption) {
        val next = _consultationContext.value.copy(crop = crop)
        _consultationContext.value = next
        recalculateDiagnosisForCurrentState(next)
    }

    fun updatePhenologicalStage(stage: PhenologicalStage) {
        val next = _consultationContext.value.copy(phenologicalStage = stage)
        _consultationContext.value = next
        recalculateDiagnosisForCurrentState(next)
    }

    fun updateSlopeLevel(slope: ParcelSlopeLevel) {
        val next = _consultationContext.value.copy(slopeLevel = slope)
        _consultationContext.value = next
        recalculateDiagnosisForCurrentState(next)
    }

    fun updateFarmerObservation(observation: String) {
        val next = _consultationContext.value.copy(farmerObservation = observation)
        _consultationContext.value = next
        recalculateDiagnosisForCurrentState(next)
    }

    fun refreshSoilSeries() {
        loadSoilSeries(forceRefresh = true)
    }

    fun loadSoilSeries(forceRefresh: Boolean = false) {
        val nextSeq = loadRequest.value.seq + 1L
        loadRequest.value = LoadRequest(seq = nextSeq, forceRefresh = forceRefresh)
    }

    fun selectExploreDepartment(departmentId: String) {
        val dept = catalog.findDepartment(departmentId) ?: return
        val provinces = catalog.provincesByDepartment[dept.id].orEmpty()
        val prov = provinces.firstOrNull() ?: return
        val municipalities = catalog.municipalitiesByProvince[prov.id].orEmpty()
        val mun = municipalities.firstOrNull() ?: return
        _exploreSelection.value = ExploreLocationSelection(
            selectedDepartment = dept,
            availableProvinces = provinces,
            selectedProvince = prov,
            availableMunicipalities = municipalities,
            selectedMunicipality = mun
        )
        clearExploredSoil()
    }

    fun selectExploreProvince(provinceId: String) {
        val current = _exploreSelection.value
        val prov = current.availableProvinces.firstOrNull { it.id == provinceId } ?: return
        val municipalities = catalog.municipalitiesByProvince[prov.id].orEmpty()
        val mun = municipalities.firstOrNull() ?: return
        _exploreSelection.value = current.copy(
            selectedProvince = prov,
            availableMunicipalities = municipalities,
            selectedMunicipality = mun
        )
        clearExploredSoil()
    }

    fun selectExploreMunicipality(municipalityId: String) {
        val current = _exploreSelection.value
        val mun = current.availableMunicipalities.firstOrNull { it.id == municipalityId } ?: return
        _exploreSelection.value = current.copy(selectedMunicipality = mun)
        clearExploredSoil()
    }

    fun clearExploredSoil() {
        exploreJob?.cancel()
        _exploredLocation.value = null
        _exploredSoilState.value = null
    }

    fun consultExploredSoil(forceRefresh: Boolean = true) {
        val targetLoc = _exploreSelection.value.toAgriculturalLocation()
        _exploredLocation.value = targetLoc
        _exploredSoilState.value = SoilUiState.Loading
        val canUseNetwork = _isOnlineAppMode.value && hasSystemInternetOrTest()

        exploreJob?.cancel()
        exploreJob = viewModelScope.launch {
            try {
                nasaPowerRepository.streamSoilSeriesForLocation(
                    location = targetLoc,
                    period = _selectedPeriod.value,
                    consultationContext = _consultationContext.value,
                    isOnline = canUseNetwork,
                    forceRefresh = forceRefresh
                ).collect { state ->
                    _exploredSoilState.value = state
                }
            } catch (ce: CancellationException) {
                throw ce
            }
        }
    }

    fun adoptExploredAsActiveLocation(onAdopted: (AgriculturalLocation) -> Unit = {}) {
        val target = _exploreSelection.value.toAgriculturalLocation().copy(
            parcelaName = "Parcela ${_exploreSelection.value.selectedMunicipality.name}",
            isActive = true
        )
        viewModelScope.launch {
            val saved = locationRepository.saveAndActivateLocation(target)
            onAdopted(saved)
        }
    }

    private suspend fun loadSoilSeriesInternal(
        location: AgriculturalLocation,
        period: NasaPowerPeriod,
        context: SoilConsultationContext,
        isOnline: Boolean,
        forceRefresh: Boolean
    ) {
        val expectedCellPeriodKey = NasaPowerAgroSeries.buildCellPeriodKey(
            latitude = location.latitude,
            longitude = location.longitude,
            periodDays = period.days
        )
        val expectedLabel = location.hierarchyLine()
        val staleState = when (val current = _soilUiState.value) {
            is SoilUiState.Success ->
                current.series.cellPeriodKey != expectedCellPeriodKey || current.series.locationId != location.id
            is SoilUiState.Cached ->
                current.series.cellPeriodKey != expectedCellPeriodKey || current.series.locationId != location.id
            is SoilUiState.Empty ->
                if (current.cellPeriodKey.isNotBlank()) {
                    current.cellPeriodKey != expectedCellPeriodKey
                } else {
                    current.locationLabel != expectedLabel || current.periodLabel != period.label
                }
            is SoilUiState.Error ->
                if (current.cellPeriodKey.isNotBlank()) {
                    current.cellPeriodKey != expectedCellPeriodKey
                } else {
                    current.locationLabel.isNotBlank() &&
                        (current.locationLabel != expectedLabel || current.periodLabel != period.label)
                }
            is SoilUiState.Loading -> false
        }
        if (staleState) {
            _soilUiState.value = SoilUiState.Loading
        }

        val canUseNetwork = isOnline && hasSystemInternetOrTest()
        try {
            nasaPowerRepository.streamSoilSeriesForLocation(
                location = location,
                period = period,
                consultationContext = context,
                isOnline = canUseNetwork,
                forceRefresh = forceRefresh
            ).collect { state ->
                _soilUiState.value = state
            }
        } catch (ce: CancellationException) {
            throw ce
        }
    }

    private fun recalculateDiagnosisForCurrentState(context: SoilConsultationContext) {
        val loc = activeLocation.value
        val expectedKey = NasaPowerAgroSeries.buildCellPeriodKey(
            latitude = loc.latitude,
            longitude = loc.longitude,
            periodDays = _selectedPeriod.value.days
        )
        when (val current = _soilUiState.value) {
            is SoilUiState.Success -> {
                if (current.series.cellPeriodKey == expectedKey && current.series.locationId == loc.id) {
                    _soilUiState.value = current.copy(
                        diagnosis = nasaPowerRepository.evaluateDiagnosis(current.series, loc, context)
                    )
                }
            }
            is SoilUiState.Cached -> {
                if (current.series.cellPeriodKey == expectedKey && current.series.locationId == loc.id) {
                    _soilUiState.value = current.copy(
                        diagnosis = nasaPowerRepository.evaluateDiagnosis(current.series, loc, context)
                    )
                }
            }
            else -> Unit
        }
    }

    private fun hasSystemInternetOrTest(): Boolean {
        val cm = getApplication<Application>()
            .getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun readInitialOnlineMode(application: Application): Boolean {
        val raw = application
            .getSharedPreferences("jarka_yapu_prefs", Context.MODE_PRIVATE)
            .getString("connectivity_mode", ConnectivityMode.OFFLINE_CAMPO.name)
        return raw == ConnectivityMode.ONLINE_NUBE.name
    }

    private data class Quadruple<A, B, C, D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D
    )
}
