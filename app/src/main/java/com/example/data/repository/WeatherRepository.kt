package com.example.data.repository

import com.example.data.local.WeatherCacheDao
import com.example.data.local.WeatherCacheEntity
import com.example.domain.AgroClimateAlertEngine
import com.example.model.AgriculturalLocation
import com.example.model.AgriculturalWeatherForecast
import com.example.model.CropAlertProfile
import com.example.model.WeatherDataSource
import com.example.model.WeatherUiState
import com.example.network.OpenMeteoService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class WeatherRepository(
    private val weatherCacheDao: WeatherCacheDao,
    private val openMeteoService: OpenMeteoService = OpenMeteoService(),
    private val alertEngine: AgroClimateAlertEngine = AgroClimateAlertEngine(),
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    private val forecastAdapter = OpenMeteoService.moshi.adapter(AgriculturalWeatherForecast::class.java)
    private val networkScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlightMutex = Mutex()
    private val inFlightByKey = mutableMapOf<String, Deferred<AgriculturalWeatherForecast>>()

    fun streamWeatherForLocation(
        location: AgriculturalLocation,
        cropProfile: CropAlertProfile = CropAlertProfile.GENERAL_ANDINO,
        isOnline: Boolean = true,
        forceRefresh: Boolean = false
    ): Flow<WeatherUiState> = flow {
        val locationKey = AgriculturalWeatherForecast.buildLocationKey(location)
        val locationLabel = location.hierarchyLine()
        val now = clock()

        val cachedForecast = readCachedForecast(locationKey, location)
        if (cachedForecast != null) {
            val isExpired = cachedForecast.isExpired(now)
            val ageMinutes = cachedForecast.cacheAgeMinutes(now)
            val alerts = alertEngine.evaluateAlerts(cachedForecast, cropProfile)

            if (!isOnline) {
                emit(
                    WeatherUiState.Cached(
                        forecast = cachedForecast,
                        alerts = alerts,
                        cacheAgeMinutes = ageMinutes,
                        isExpired = isExpired,
                        isRefreshing = false
                    )
                )
                return@flow
            }

            if (!forceRefresh && !isExpired) {
                emit(
                    WeatherUiState.Cached(
                        forecast = cachedForecast,
                        alerts = alerts,
                        cacheAgeMinutes = ageMinutes,
                        isExpired = false,
                        isRefreshing = false
                    )
                )
                return@flow
            }

            emit(
                WeatherUiState.Cached(
                    forecast = cachedForecast,
                    alerts = alerts,
                    cacheAgeMinutes = ageMinutes,
                    isExpired = isExpired,
                    isRefreshing = true
                )
            )
        } else {
            if (!isOnline) {
                emit(
                    WeatherUiState.Empty(
                        locationLabel = locationLabel,
                        message = "Sin pronóstico guardado en caché local para $locationLabel. Conéctate a internet para consultar Open-Meteo sin inventar datos.",
                        locationKey = locationKey
                    )
                )
                return@flow
            }
            emit(WeatherUiState.Loading)
        }

        try {
            val freshForecast = fetchAndDeduplicate(location, locationKey)
            saveForecastToCache(freshForecast)
            val freshAlerts = alertEngine.evaluateAlerts(freshForecast, cropProfile)
            emit(
                WeatherUiState.Success(
                    forecast = freshForecast,
                    alerts = freshAlerts,
                    cacheAgeMinutes = 0L,
                    isRefreshing = false
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val errorMsg = e.localizedMessage
                ?: "No se pudo actualizar el pronóstico desde Open-Meteo."
            if (cachedForecast != null) {
                val nowAfterFail = clock()
                emit(
                    WeatherUiState.Cached(
                        forecast = cachedForecast,
                        alerts = alertEngine.evaluateAlerts(cachedForecast, cropProfile),
                        cacheAgeMinutes = cachedForecast.cacheAgeMinutes(nowAfterFail),
                        isExpired = cachedForecast.isExpired(nowAfterFail),
                        isRefreshing = false,
                        refreshErrorMessage = errorMsg
                    )
                )
            } else {
                emit(
                    WeatherUiState.Error(
                        message = errorMsg,
                        canRetry = true,
                        locationLabel = locationLabel,
                        locationKey = locationKey
                    )
                )
            }
        }
    }

    suspend fun getCachedForecastSnapshot(location: AgriculturalLocation): AgriculturalWeatherForecast? {
        val locationKey = AgriculturalWeatherForecast.buildLocationKey(location)
        return readCachedForecast(locationKey, location)
    }

    private suspend fun fetchAndDeduplicate(
        location: AgriculturalLocation,
        locationKey: String
    ): AgriculturalWeatherForecast {
        val deferred = inFlightMutex.withLock {
            inFlightByKey[locationKey] ?: networkScope.async {
                try {
                    openMeteoService.fetchForecast(location)
                } finally {
                    inFlightMutex.withLock {
                        inFlightByKey.remove(locationKey)
                    }
                }
            }.also { inFlightByKey[locationKey] = it }
        }
        return deferred.await()
    }

    private suspend fun readCachedForecast(
        locationKey: String,
        location: AgriculturalLocation
    ): AgriculturalWeatherForecast? = withContext(Dispatchers.IO) {
        val entity = weatherCacheDao.getByLocationKey(locationKey)
        println("DEBUG_WEATHER_REPO readCachedForecast key=$locationKey entityFound=${entity != null}")
        if (entity == null) return@withContext null
        runCatching {
            forecastAdapter.fromJson(entity.forecastJson)?.copy(
                departmentName = location.departmentName,
                provinceName = location.provinceName,
                municipalityName = location.municipalityName,
                communityName = location.communityName,
                parcelaName = location.parcelaName,
                sourceName = WeatherDataSource.ROOM_CACHE.displayName
            )
        }.onFailure {
            println("DEBUG_WEATHER_REPO parse failed: $it")
        }.getOrNull()
    }

    private suspend fun saveForecastToCache(forecast: AgriculturalWeatherForecast) =
        withContext(Dispatchers.IO) {
            val json = forecastAdapter.toJson(forecast)
            val entity = WeatherCacheEntity(
                locationKey = forecast.locationKey,
                locationId = forecast.locationId,
                departmentName = forecast.departmentName,
                provinceName = forecast.provinceName,
                municipalityName = forecast.municipalityName,
                communityName = forecast.communityName,
                parcelaName = forecast.parcelaName,
                latitude = forecast.queriedLatitude,
                longitude = forecast.queriedLongitude,
                fetchedAtMillis = forecast.fetchedAtMillis,
                validUntilMillis = forecast.validUntilMillis,
                sourceName = forecast.sourceName,
                timezone = forecast.timezone,
                currentTempC = forecast.current.temperatureC,
                apparentTempC = forecast.current.apparentTemperatureC,
                humidityPct = forecast.current.relativeHumidityPct,
                precipitationMm = forecast.current.precipitationMm,
                windSpeedKmh = forecast.current.windSpeedKmh,
                windGustsKmh = forecast.current.windGustsKmh,
                forecastJson = json
            )
            weatherCacheDao.upsert(entity)
        }
}
