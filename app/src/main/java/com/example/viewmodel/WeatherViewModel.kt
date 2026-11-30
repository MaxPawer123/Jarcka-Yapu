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
import com.example.model.AgriculturalWeatherForecast
import com.example.model.AgroClimateAlert
import com.example.model.ConnectivityMode
import com.example.model.CropAlertProfile
import com.example.model.WeatherUiState
import kotlinx.coroutines.CancellationException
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

    private val _isOnlineAppMode = MutableStateFlow(readInitialOnlineMode(application))
    val isOnlineAppMode: StateFlow<Boolean> = _isOnlineAppMode.asStateFlow()

    private val _weatherUiState = MutableStateFlow<WeatherUiState>(WeatherUiState.Loading)
    val weatherUiState: StateFlow<WeatherUiState> = _weatherUiState.asStateFlow()

    val crossClimateAlertSummary: StateFlow<String?> = combine(
        activeLocation,
        _weatherUiState,
        _selectedCropProfile
    ) { loc, state, cropProfile ->
        val expectedKey = AgriculturalWeatherForecast.buildLocationKey(loc)
        val forecast = when (state) {
            is WeatherUiState.Success -> state.forecast
            is WeatherUiState.Cached -> state.forecast
            else -> null
        }?.takeIf { it.locationKey == expectedKey } ?: return@combine null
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

    val activeAlerts: StateFlow<List<AgroClimateAlert>> = combine(
        activeLocation,
        _weatherUiState,
        _selectedCropProfile
    ) { loc, state, _ ->
        val expectedKey = AgriculturalWeatherForecast.buildLocationKey(loc)
        when (state) {
            is WeatherUiState.Success ->
                if (state.forecast.locationKey == expectedKey) state.alerts else emptyList()
            is WeatherUiState.Cached ->
                if (state.forecast.locationKey == expectedKey) state.alerts else emptyList()
            else -> emptyList()
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private data class LoadRequest(val seq: Long = 0L, val forceRefresh: Boolean = false)

    private val loadRequest = MutableStateFlow(LoadRequest())
    private var lastConsumedSeq = 0L

    init {
        viewModelScope.launch {
            combine(
                activeLocation,
                _isOnlineAppMode,
                loadRequest
            ) { location, isOnline, req ->
                Triple(location, isOnline, req)
            }.collectLatest { (location, isOnline, req) ->
                val shouldForce = req.forceRefresh && req.seq != lastConsumedSeq
                lastConsumedSeq = req.seq
                loadWeatherInternal(
                    location = location,
                    cropProfile = _selectedCropProfile.value,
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

    fun selectCropProfile(profile: CropAlertProfile) {
        if (_selectedCropProfile.value == profile) return
        _selectedCropProfile.value = profile
        recalculateAlertsForCurrentState(profile)
    }

    fun refreshWeather() {
        println("DEBUG_WEATHER refreshWeather clicked, current=${_weatherUiState.value::class.simpleName}")
        loadWeather(forceRefresh = true)
    }

    fun loadWeather(forceRefresh: Boolean = false) {
        val nextSeq = loadRequest.value.seq + 1L
        loadRequest.value = LoadRequest(seq = nextSeq, forceRefresh = forceRefresh)
    }

    private suspend fun loadWeatherInternal(
        location: AgriculturalLocation,
        cropProfile: CropAlertProfile,
        isOnline: Boolean,
        forceRefresh: Boolean
    ) {
        val targetKey = AgriculturalWeatherForecast.buildLocationKey(location)
        val targetLabel = location.hierarchyLine()
        println("DEBUG_WEATHER loadWeatherInternal key=$targetKey isOnline=$isOnline force=$forceRefresh")
        val staleState = when (val current = _weatherUiState.value) {
            is WeatherUiState.Success -> current.forecast.locationKey != targetKey
            is WeatherUiState.Cached -> current.forecast.locationKey != targetKey
            is WeatherUiState.Empty ->
                if (current.locationKey.isNotBlank()) current.locationKey != targetKey else current.locationLabel != targetLabel
            is WeatherUiState.Error ->
                if (current.locationKey.isNotBlank()) current.locationKey != targetKey else current.locationLabel.isNotBlank() && current.locationLabel != targetLabel
            is WeatherUiState.Loading -> false
        }
        if (staleState) {
            _weatherUiState.value = WeatherUiState.Loading
        }

        val canUseNetwork = isOnline && hasSystemInternetOrTest()
        try {
            weatherRepository.streamWeatherForLocation(
                location = location,
                cropProfile = cropProfile,
                isOnline = canUseNetwork,
                forceRefresh = forceRefresh
            ).collect { uiState ->
                println("DEBUG_WEATHER emit ${uiState::class.simpleName}")
                _weatherUiState.value = uiState
            }
        } catch (ce: CancellationException) {
            throw ce
        }
    }

    private fun recalculateAlertsForCurrentState(profile: CropAlertProfile) {
        val expectedKey = AgriculturalWeatherForecast.buildLocationKey(activeLocation.value)
        when (val current = _weatherUiState.value) {
            is WeatherUiState.Success -> {
                if (current.forecast.locationKey == expectedKey) {
                    _weatherUiState.value = current.copy(
                        alerts = alertEngine.evaluateAlerts(current.forecast, profile)
                    )
                }
            }
            is WeatherUiState.Cached -> {
                if (current.forecast.locationKey == expectedKey) {
                    _weatherUiState.value = current.copy(
                        alerts = alertEngine.evaluateAlerts(current.forecast, profile)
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
}
