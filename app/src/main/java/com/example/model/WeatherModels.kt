package com.example.model

import java.util.Locale

enum class WeatherDataSource(val displayName: String) {
    OPEN_METEO("Open-Meteo"),
    ROOM_CACHE("Caché local Room")
}

data class CurrentWeatherCondition(
    val temperatureC: Double,
    val apparentTemperatureC: Double,
    val relativeHumidityPct: Int,
    val precipitationMm: Double,
    val rainMm: Double,
    val weatherCode: Int,
    val weatherDescription: String,
    val windSpeedKmh: Double,
    val windDirectionDeg: Int,
    val windDirectionCardinal: String,
    val windGustsKmh: Double,
    val observationTimeIso: String
)

data class HourlyForecastPoint(
    val timeIso: String,
    val hourLabel: String,
    val temperatureC: Double,
    val relativeHumidityPct: Int,
    val precipitationProbabilityPct: Int,
    val precipitationMm: Double,
    val windSpeedKmh: Double,
    val windGustsKmh: Double
)

data class DailyForecastPoint(
    val dateIso: String,
    val dayLabel: String,
    val tempMaxC: Double,
    val tempMinC: Double,
    val precipitationSumMm: Double,
    val precipitationProbabilityMaxPct: Int,
    val windSpeedMaxKmh: Double,
    val windGustsMaxKmh: Double,
    val et0FaoEvapotranspirationMm: Double,
    val sunriseIso: String,
    val sunsetIso: String,
    val weatherCode: Int,
    val weatherDescription: String
)

data class AgriculturalWeatherForecast(
    val locationId: String,
    val locationKey: String,
    val departmentName: String,
    val provinceName: String,
    val municipalityName: String,
    val communityName: String,
    val parcelaName: String,
    val ecologicalRegion: String?,
    val queriedLatitude: Double,
    val queriedLongitude: Double,
    val responseLatitude: Double,
    val responseLongitude: Double,
    val timezone: String,
    val sourceName: String = WeatherDataSource.OPEN_METEO.displayName,
    val fetchedAtMillis: Long,
    val validUntilMillis: Long,
    val current: CurrentWeatherCondition,
    val hourlyForecast: List<HourlyForecastPoint>,
    val dailyForecast: List<DailyForecastPoint>
) {
    fun fullLocationHierarchy(): String = buildList {
        if (departmentName.isNotBlank()) add(departmentName)
        if (provinceName.isNotBlank()) add("Prov. $provinceName")
        if (municipalityName.isNotBlank()) add(municipalityName)
        if (communityName.isNotBlank()) add(communityName)
        if (parcelaName.isNotBlank()) add(parcelaName)
    }.joinToString(" · ")

    fun todayForecast(): DailyForecastPoint? = dailyForecast.firstOrNull()

    fun cacheAgeMinutes(nowMillis: Long = System.currentTimeMillis()): Long =
        ((nowMillis - fetchedAtMillis).coerceAtLeast(0L)) / 60_000L

    fun isExpired(nowMillis: Long = System.currentTimeMillis()): Boolean =
        nowMillis > validUntilMillis

    companion object {
        fun buildLocationKey(location: AgriculturalLocation): String {
            val lat4 = String.format(Locale.US, "%.4f", location.latitude)
            val lon4 = String.format(Locale.US, "%.4f", location.longitude)
            return "${location.id}|$lat4|$lon4"
        }
    }
}

enum class AgroAlertRiskLevel(val label: String, val sortOrder: Int) {
    CRITICO("Crítico", 0),
    ALTO("Alto", 1),
    MODERADO("Moderado", 2),
    BAJO("Bajo", 3);

    fun toUrgencyLevel(): UrgencyLevel = when (this) {
        CRITICO, ALTO -> UrgencyLevel.ALTO
        MODERADO -> UrgencyLevel.MEDIO
        BAJO -> UrgencyLevel.BAJO
    }
}

enum class AgroAlertType(val displayName: String) {
    HELADA("Riesgo de helada"),
    VIENTO_FUERTE("Viento fuerte"),
    LLUVIA("Lluvia significativa"),
    TEMPERATURA_ELEVADA("Temperaturas elevadas"),
    LABORES_DESFAVORABLES("Condiciones desfavorables para labores agrícolas"),
    DEFICIT_HIDRICO("Posible déficit hídrico")
}

enum class CropAlertProfile(val displayName: String) {
    GENERAL_ANDINO("Cultivo general"),
    PAPA("Papa"),
    QUINUA("Quinua"),
    HABA("Haba"),
    MAIZ("Maíz"),
    SOYA_ORIENTE("Soya / Arroz"),
    HORTALIZAS("Hortalizas")
}

data class AgroClimateAlert(
    val id: String,
    val type: AgroAlertType,
    val riskLevel: AgroAlertRiskLevel,
    val locationLabel: String,
    val dateTimeLabel: String,
    val meteorologicalVariable: String,
    val forecastedValue: String,
    val appliedThreshold: String,
    val explanation: String,
    val preventiveRecommendation: String,
    val isOfficialSenamhiAlert: Boolean = false,
    val sourceClassification: String = "Alerta orientativa Jark'a Yapu (no oficial SENAMHI)"
)

sealed interface WeatherUiState {
    data object Loading : WeatherUiState

    data class Success(
        val forecast: AgriculturalWeatherForecast,
        val alerts: List<AgroClimateAlert>,
        val cacheAgeMinutes: Long = 0L,
        val isRefreshing: Boolean = false
    ) : WeatherUiState

    data class Cached(
        val forecast: AgriculturalWeatherForecast,
        val alerts: List<AgroClimateAlert>,
        val cacheAgeMinutes: Long,
        val isExpired: Boolean,
        val isRefreshing: Boolean = false,
        val refreshErrorMessage: String? = null
    ) : WeatherUiState

    data class Empty(
        val locationLabel: String,
        val message: String,
        val locationKey: String = ""
    ) : WeatherUiState

    data class Error(
        val message: String,
        val canRetry: Boolean = true,
        val locationLabel: String = "",
        val locationKey: String = ""
    ) : WeatherUiState
}
