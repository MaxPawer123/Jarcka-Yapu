package com.example.network

import com.example.BuildConfig
import com.example.model.AgriculturalLocation
import com.example.model.AgriculturalWeatherForecast
import com.example.model.CurrentWeatherCondition
import com.example.model.DailyForecastPoint
import com.example.model.HourlyForecastPoint
import com.example.model.WeatherDataSource
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

class OpenMeteoException(
    message: String,
    val httpCode: Int? = null,
    cause: Throwable? = null
) : IOException(message, cause)

class OpenMeteoService(
    private val api: OpenMeteoApi = createDefaultApi(),
    private val cacheTtlMillis: Long = DEFAULT_CACHE_TTL_MILLIS,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {

    suspend fun fetchForecast(location: AgriculturalLocation): AgriculturalWeatherForecast =
        withContext(Dispatchers.IO) {
            validateCoordinates(location.latitude, location.longitude)

            val response = try {
                api.getForecast(
                    latitude = location.latitude,
                    longitude = location.longitude
                )
            } catch (io: IOException) {
                throw OpenMeteoException(
                    "No se pudo conectar con Open-Meteo: ${io.localizedMessage ?: "verifica tu conexión a internet"}.",
                    cause = io
                )
            } catch (e: Exception) {
                throw OpenMeteoException(
                    "Error inesperado consultando Open-Meteo: ${e.localizedMessage ?: "error de red"}.",
                    cause = e
                )
            }

            if (!response.isSuccessful) {
                val errorReason = parseErrorReason(response.errorBody()?.string())
                val detail = errorReason ?: "código HTTP ${response.code()}"
                throw OpenMeteoException(
                    message = "Open-Meteo respondió con error ($detail).",
                    httpCode = response.code()
                )
            }

            val body = response.body()
                ?: throw OpenMeteoException("Open-Meteo devolvió una respuesta vacía.")

            if (body.error == true) {
                throw OpenMeteoException(
                    body.reason ?: "Open-Meteo rechazó la solicitud meteorológica."
                )
            }

            mapDtoToDomain(body, location, clock())
        }

    fun mapDtoToDomain(
        dto: WeatherResponseDto,
        location: AgriculturalLocation,
        fetchedAtMillis: Long = System.currentTimeMillis()
    ): AgriculturalWeatherForecast {
        val currentDto = dto.current
            ?: throw OpenMeteoException("La respuesta de Open-Meteo no contiene condiciones actuales ('current').")

        val dailyDto = dto.daily
        val hourlyDto = dto.hourly

        val dailyPoints = buildDailyPoints(dailyDto)
        val hourlyPoints = buildHourlyPoints(hourlyDto)

        val fallbackMinTemp = dailyPoints.firstOrNull()?.tempMinC ?: currentDto.temperature2m ?: 0.0
        val currentTemp = currentDto.temperature2m ?: fallbackMinTemp
        val windDir = currentDto.windDirection10m ?: 0
        val weatherCode = currentDto.weatherCode ?: dailyPoints.firstOrNull()?.weatherCode ?: 0

        val current = CurrentWeatherCondition(
            temperatureC = currentTemp,
            apparentTemperatureC = currentDto.apparentTemperature ?: currentTemp,
            relativeHumidityPct = (currentDto.relativeHumidity2m ?: 50).coerceIn(0, 100),
            precipitationMm = (currentDto.precipitation ?: 0.0).coerceAtLeast(0.0),
            rainMm = (currentDto.rain ?: currentDto.precipitation ?: 0.0).coerceAtLeast(0.0),
            weatherCode = weatherCode,
            weatherDescription = describeWmoCode(weatherCode),
            windSpeedKmh = (currentDto.windSpeed10m ?: 0.0).coerceAtLeast(0.0),
            windDirectionDeg = ((windDir % 360) + 360) % 360,
            windDirectionCardinal = degreesToCardinal(windDir),
            windGustsKmh = (currentDto.windGusts10m ?: currentDto.windSpeed10m ?: 0.0).coerceAtLeast(0.0),
            observationTimeIso = currentDto.time.orEmpty()
        )

        return AgriculturalWeatherForecast(
            locationId = location.id,
            locationKey = AgriculturalWeatherForecast.buildLocationKey(location),
            departmentName = location.departmentName,
            provinceName = location.provinceName,
            municipalityName = location.municipalityName,
            communityName = location.communityName,
            parcelaName = location.parcelaName,
            ecologicalRegion = location.ecologicalRegion,
            queriedLatitude = location.latitude,
            queriedLongitude = location.longitude,
            responseLatitude = dto.latitude ?: location.latitude,
            responseLongitude = dto.longitude ?: location.longitude,
            timezone = dto.timezone ?: OpenMeteoApi.DEFAULT_TIMEZONE,
            sourceName = WeatherDataSource.OPEN_METEO.displayName,
            fetchedAtMillis = fetchedAtMillis,
            validUntilMillis = fetchedAtMillis + cacheTtlMillis,
            current = current,
            hourlyForecast = hourlyPoints,
            dailyForecast = dailyPoints
        )
    }

    private fun buildHourlyPoints(hourly: HourlyWeatherDto?): List<HourlyForecastPoint> {
        val times = hourly?.time ?: return emptyList()
        return times.mapIndexedNotNull { index, rawTime ->
            val timeIso = rawTime?.takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
            val temp = hourly.temperature2m?.getOrNull(index) ?: return@mapIndexedNotNull null
            val hourLabel = extractHourLabel(timeIso)
            HourlyForecastPoint(
                timeIso = timeIso,
                hourLabel = hourLabel,
                temperatureC = temp,
                relativeHumidityPct = (hourly.relativeHumidity2m?.getOrNull(index) ?: 50).coerceIn(0, 100),
                precipitationProbabilityPct = (hourly.precipitationProbability?.getOrNull(index) ?: 0).coerceIn(0, 100),
                precipitationMm = (hourly.precipitation?.getOrNull(index) ?: 0.0).coerceAtLeast(0.0),
                windSpeedKmh = (hourly.windSpeed10m?.getOrNull(index) ?: 0.0).coerceAtLeast(0.0),
                windGustsKmh = (hourly.windGusts10m?.getOrNull(index) ?: 0.0).coerceAtLeast(0.0)
            )
        }
    }

    private fun buildDailyPoints(daily: DailyWeatherDto?): List<DailyForecastPoint> {
        val times = daily?.time ?: return emptyList()
        return times.mapIndexedNotNull { index, rawDate ->
            val dateIso = rawDate?.takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
            val tMax = daily.temperature2mMax?.getOrNull(index) ?: return@mapIndexedNotNull null
            val tMin = daily.temperature2mMin?.getOrNull(index) ?: tMax
            val code = daily.weatherCode?.getOrNull(index) ?: 0
            DailyForecastPoint(
                dateIso = dateIso,
                dayLabel = formatDayLabel(dateIso, index),
                tempMaxC = tMax,
                tempMinC = tMin,
                precipitationSumMm = (daily.precipitationSum?.getOrNull(index) ?: 0.0).coerceAtLeast(0.0),
                precipitationProbabilityMaxPct = (daily.precipitationProbabilityMax?.getOrNull(index) ?: 0).coerceIn(0, 100),
                windSpeedMaxKmh = (daily.windSpeed10mMax?.getOrNull(index) ?: 0.0).coerceAtLeast(0.0),
                windGustsMaxKmh = (daily.windGusts10mMax?.getOrNull(index) ?: 0.0).coerceAtLeast(0.0),
                et0FaoEvapotranspirationMm = (daily.et0FaoEvapotranspiration?.getOrNull(index) ?: 0.0).coerceAtLeast(0.0),
                sunriseIso = extractTimeOnly(daily.sunrise?.getOrNull(index)),
                sunsetIso = extractTimeOnly(daily.sunset?.getOrNull(index)),
                weatherCode = code,
                weatherDescription = describeWmoCode(code)
            )
        }
    }

    private fun parseErrorReason(errorJson: String?): String? {
        if (errorJson.isNullOrBlank()) return null
        return runCatching {
            moshi.adapter(WeatherResponseDto::class.java).fromJson(errorJson)?.reason
        }.getOrNull()
    }

    private fun validateCoordinates(latitude: Double, longitude: Double) {
        if (latitude.isNaN() || longitude.isNaN() ||
            latitude !in -90.0..90.0 || longitude !in -180.0..180.0
        ) {
            throw OpenMeteoException(
                "Coordenadas inválidas para consultar Open-Meteo (lat=$latitude, lon=$longitude)."
            )
        }
    }

    companion object {
        const val DEFAULT_CACHE_TTL_MILLIS = 60L * 60L * 1000L

        val moshi: Moshi by lazy {
            Moshi.Builder()
                .addLast(KotlinJsonAdapterFactory())
                .build()
        }

        fun createDefaultApi(
            baseUrl: String = OpenMeteoApi.BASE_URL,
            client: OkHttpClient = createDefaultClient()
        ): OpenMeteoApi {
            return Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(OpenMeteoApi::class.java)
        }

        fun createDefaultClient(): OkHttpClient {
            val builder = OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .writeTimeout(12, TimeUnit.SECONDS)
            if (BuildConfig.DEBUG) {
                val logger = HttpLoggingInterceptor().apply {
                    level = HttpLoggingInterceptor.Level.BASIC
                }
                builder.addInterceptor(logger)
            }
            return builder.build()
        }

        fun describeWmoCode(code: Int): String = when (code) {
            0 -> "Cielo despejado"
            1 -> "Mayormente despejado"
            2 -> "Parcialmente nublado"
            3 -> "Nublado"
            45, 48 -> "Neblina o escarcha matinal"
            51, 53, 55 -> "Llovizna"
            56, 57 -> "Llovizna helada"
            61 -> "Lluvia ligera"
            63 -> "Lluvia moderada"
            65 -> "Lluvia fuerte"
            66, 67 -> "Lluvia fría / aguanieve"
            71, 73, 75, 77 -> "Nieve o granizo menudo"
            80 -> "Chubascos ligeros"
            81 -> "Chubascos moderados"
            82 -> "Chubascos intensos"
            85, 86 -> "Chubascos de nieve/granizo"
            95 -> "Tormenta eléctrica"
            96, 99 -> "Tormenta con granizo"
            else -> "Condición variable (código $code)"
        }

        fun degreesToCardinal(degrees: Int): String {
            val normalized = ((degrees % 360) + 360) % 360
            val dirs = listOf("N", "NE", "E", "SE", "S", "SO", "O", "NO")
            val index = ((normalized / 45.0).roundToInt()) % 8
            return dirs[index]
        }

        private fun extractHourLabel(timeIso: String): String {
            val tIndex = timeIso.indexOf('T')
            return if (tIndex != -1 && timeIso.length >= tIndex + 6) {
                timeIso.substring(tIndex + 1, tIndex + 6)
            } else {
                timeIso.takeLast(5)
            }
        }

        private fun extractTimeOnly(iso: String?): String {
            if (iso.isNullOrBlank()) return "--:--"
            val tIndex = iso.indexOf('T')
            return if (tIndex != -1 && iso.length >= tIndex + 6) {
                iso.substring(tIndex + 1, tIndex + 6)
            } else {
                iso
            }
        }

        private fun formatDayLabel(dateIso: String, index: Int): String {
            if (index == 0) return "Hoy"
            if (index == 1) return "Mañana"
            val parts = dateIso.split("-")
            return if (parts.size == 3) {
                String.format(Locale.US, "%s/%s", parts[2], parts[1])
            } else {
                dateIso
            }
        }
    }
}
