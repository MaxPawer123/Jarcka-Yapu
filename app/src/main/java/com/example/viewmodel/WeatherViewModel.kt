package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.JarkaYapuDatabase
import com.example.data.repository.LocationRepository
import com.example.data.repository.WeatherRepository
import com.example.domain.AgroClimateAlertEngine
import com.example.model.AgriculturalLocation
import com.example.model.AgroClimateAlert
import com.example.model.ConnectivityMode
import com.example.model.CropAlertProfile
import com.example.model.WeatherUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class WeatherViewModel(application: Application) : AndroidViewModel(application) {

    private val database = JarkaYapuDatabase.getInstance(application)
    private val locationRepository = LocationRepository.getInstance(application)
    private val alertEngine = AgroClimateAlertEngine()
    private val weatherRepository = WeatherRepository(
        weatherCacheDao = database.weatherCacheDao(),
        alertEngine = alertEngine
    )

    val activeLocation: StateFlow<AgriculturalLocation> = locationRepository.activeLocation

    private val _selectedCropProfile = MutableStateFlow(CropAlertProfile.GENERAL_ANDINO)
    val selectedCropProfile: StateFlow<CropAlertProfile> = _selectedCropProfile.asStateFlow()

    private val _isOnlineAppMode = MutableStateFlow(true)
    val isOnlineAppMode: StateFlow<Boolean> = _isOnlineAppMode.asStateFlow()

    private val _weatherUiState = MutableStateFlow<WeatherUiState>(WeatherUiState.Loading)
    val weatherUiState: StateFlow<WeatherUiState> = _weatherUiState.asStateFlow()

    val crossClimateAlertSummary: StateFlow<String?> = combine(
        _weatherUiState,
        _selectedCropProfile
    ) { state, cropProfile ->
        val forecast = when (state) {
            is WeatherUiState.Success -> state.forecast
            is WeatherUiState.Cached -> state.forecast
            else -> null
        } ?: return@combine null
        val alerts = when (state) {
            is WeatherUiState.Success -> state.alerts
            is WeatherUiState.Cached -> state.alerts
            else -> emptyList()
        }
        alertEngine.buildCrossClimateSummary(
            forecast = forecast,
            alerts = alerts,
            cropName = if (cropProfile == CropAlertProfile.GENERAL_ANDINO) "" else cropProfile.displayName
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    val activeAlerts: StateFlow<List<AgroClimateAlert>> = _weatherUiState
        .let { flow ->
            combine(flow, _selectedCropProfile) { state, _ ->
                when (state) {
                    is WeatherUiState.Success -> state.alerts
                    is WeatherUiState.Cached -> state.alerts
                    else -> emptyList()
                }
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )
        }

    private var activeLoadJob: Job? = null

    init {
        viewModelScope.launch {
            activeLocation.collectLatest { location ->
                loadWeatherInternal(
                    location = location,
                    cropProfile = _selectedCropProfile.value,
                    forceRefresh = false
                )
            }
        }
    }

    fun syncConnectivityMode(mode: ConnectivityMode) {
        val nextOnline = mode == ConnectivityMode.ONLINE_NUBE
        if (_isOnlineAppMode.value != nextOnline) {
            _isOnlineAppMode.value = nextOnline
            loadWeather(forceRefresh = false)
        }
    }

    fun selectCropProfile(profile: CropAlertProfile) {
        if (_selectedCropProfile.value == profile) return
        _selectedCropProfile.value = profile
        recalculateAlertsForCurrentState(profile)
    }

    fun refreshWeather() {
        loadWeather(forceRefresh = true)
    }

    fun loadWeather(forceRefresh: Boolean = false) {
        val currentLocation = activeLocation.value
        val currentProfile = _selectedCropProfile.value
        activeLoadJob?.cancel()
        activeLoadJob = viewModelScope.launch {
            loadWeatherInternal(
                location = currentLocation,
                cropProfile = currentProfile,
                forceRefresh = forceRefresh
            )
        }
    }

    private suspend fun loadWeatherInternal(
        location: AgriculturalLocation,
        cropProfile: CropAlertProfile,
        forceRefresh: Boolean
    ) {
        val canUseNetwork = _isOnlineAppMode.value && hasSystemInternetOrTest()
        try {
            weatherRepository.streamWeatherForLocation(
                location = location,
                cropProfile = cropProfile,
                isOnline = canUseNetwork,
                forceRefresh = forceRefresh
            ).collect { uiState ->
                _weatherUiState.value = uiState
            }
        } catch (ce: CancellationException) {
            throw ce
        }
    }

    private fun recalculateAlertsForCurrentState(profile: CropAlertProfile) {
        when (val current = _weatherUiState.value) {
            is WeatherUiState.Success -> {
                _weatherUiState.value = current.copy(
                    alerts = alertEngine.evaluateAlerts(current.forecast, profile)
                )
            }
            is WeatherUiState.Cached -> {
                _weatherUiState.value = current.copy(
                    alerts = alertEngine.evaluateAlerts(current.forecast, profile)
                )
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
}
