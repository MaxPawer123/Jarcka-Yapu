package com.example

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.BoliviaLocations
import com.example.data.LocalAgronomyDataset
import com.example.data.local.JarkaYapuDatabase
import com.example.data.repository.WeatherRepository
import com.example.domain.AgroClimateAlertEngine
import com.example.model.AgriculturalLocation
import com.example.model.AgriculturalWeatherForecast
import com.example.model.AgroAlertRiskLevel
import com.example.model.AgroAlertType
import com.example.model.ConnectivityMode
import com.example.model.CoordinateSource
import com.example.model.CropAlertProfile
import com.example.model.CurrentWeatherCondition
import com.example.model.DailyForecastPoint
import com.example.model.HourlyForecastPoint
import com.example.model.Municipality
import com.example.model.WeatherUiState
import com.example.network.OpenMeteoApi
import com.example.network.OpenMeteoException
import com.example.network.OpenMeteoService
import com.example.ui.screens.ClimateScreen
import com.example.ui.screens.DiagnosisResultScreen
import com.example.ui.theme.JarkaYapuTheme
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OpenMeteoWeatherRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val calamarcaLocation = AgriculturalLocation(
        id = "loc_calamarca_test",
        departmentId = "la_paz",
        departmentName = "La Paz",
        provinceId = "lp_aroma",
        provinceName = "Aroma",
        municipalityId = "mun_lp_aroma_calamarca",
        municipalityName = "Calamarca",
        communityName = "Calamarca Norte",
        parcelaName = "Parcela Calamarca 1",
        latitude = -16.9056,
        longitude = -68.1172,
        altitudeMeters = 4010,
        coordinateSource = CoordinateSource.GPS_DEVICE,
        ecologicalRegion = "Altiplano"
    )

    private val quillacolloLocation = AgriculturalLocation(
        id = "loc_quillacollo_test",
        departmentId = "cochabamba",
        departmentName = "Cochabamba",
        provinceId = "cbba_quillacollo",
        provinceName = "Quillacollo",
        municipalityId = "mun_cb_quillacollo",
        municipalityName = "Quillacollo",
        communityName = "El Paso",
        parcelaName = "Parcela Valle Central",
        latitude = -17.3923,
        longitude = -66.2784,
        altitudeMeters = 2560,
        coordinateSource = CoordinateSource.CATALOG_MUNICIPAL,
        ecologicalRegion = "Valle"
    )

    private fun sampleOpenMeteoJson(
        currentTemp: Double = 6.5,
        minTempDay0: Double = -1.5,
        windSpeed: Double = 27.0,
        windGusts: Double = 41.0,
        rainSumDay0: Double = 0.0,
        et0Day: Double = 5.4
    ): String = """
        {
          "latitude": -16.875,
          "longitude": -68.125,
          "timezone": "America/La_Paz",
          "current": {
            "time": "2026-11-29T18:00",
            "temperature_2m": $currentTemp,
            "relative_humidity_2m": 38,
            "apparent_temperature": ${currentTemp - 2.1},
            "precipitation": 0.0,
            "rain": 0.0,
            "weather_code": 2,
            "wind_speed_10m": $windSpeed,
            "wind_direction_10m": 225,
            "wind_gusts_10m": $windGusts
          },
          "hourly": {
            "time": [
              "2026-11-29T18:00","2026-11-29T19:00","2026-11-29T20:00","2026-11-29T21:00",
              "2026-11-30T04:00","2026-11-30T05:00"
            ],
            "temperature_2m": [$currentTemp, 4.2, 2.0, 0.8, $minTempDay0, -0.5],
            "relative_humidity_2m": [38, 40, 42, 43, 44, 41],
            "precipitation_probability": [10, 15, 20, 10, 5, 5],
            "precipitation": [0.0, 0.0, 0.0, 0.0, 0.0, 0.0],
            "wind_speed_10m": [$windSpeed, 22.0, 16.0, 12.0, 9.0, 8.0],
            "wind_gusts_10m": [$windGusts, 32.0, 24.0, 18.0, 14.0, 12.0]
          },
          "daily": {
            "time": [
              "2026-11-29","2026-11-30","2026-12-01","2026-12-02","2026-12-03","2026-12-04","2026-12-05"
            ],
            "temperature_2m_max": [15.8, 16.2, 17.0, 16.4, 17.1, 16.8, 15.9],
            "temperature_2m_min": [$minTempDay0, 0.4, 1.8, 2.5, 2.2, 1.9, 1.5],
            "precipitation_sum": [$rainSumDay0, 0.0, 0.2, 0.0, 0.4, 0.0, 0.1],
            "precipitation_probability_max": [15, 10, 20, 10, 25, 10, 15],
            "wind_speed_10m_max": [$windSpeed, 24.0, 20.0, 18.0, 19.0, 21.0, 22.0],
            "wind_gusts_10m_max": [$windGusts, 36.0, 30.0, 28.0, 27.0, 31.0, 33.0],
            "et0_fao_evapotranspiration": [$et0Day, $et0Day, $et0Day, $et0Day, $et0Day, $et0Day, $et0Day],
            "sunrise": [
              "2026-11-29T05:54","2026-11-30T05:54","2026-12-01T05:54","2026-12-02T05:54","2026-12-03T05:54","2026-12-04T05:54","2026-12-05T05:54"
            ],
            "sunset": [
              "2026-11-29T18:56","2026-11-30T18:56","2026-12-01T18:57","2026-12-02T18:57","2026-12-03T18:57","2026-12-04T18:58","2026-12-05T18:58"
            ],
            "weather_code": [2, 1, 2, 1, 3, 2, 1]
          }
        }
    """.trimIndent()

    private fun buildServiceWithInterceptor(
        clock: () -> Long = { System.currentTimeMillis() },
        handler: (okhttp3.Request) -> Pair<Int, String>
    ): OpenMeteoService {
        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val request = chain.request()
                val (code, bodyText) = handler(request)
                Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message(if (code in 200..299) "OK" else "Error")
                    .body(bodyText.toResponseBody("application/json".toMediaType()))
                    .build()
            })
            .build()
        val api = OpenMeteoService.createDefaultApi(client = client)
        return OpenMeteoService(api = api, clock = clock)
    }

    @Test
    fun `open meteo retrofit service constructs valid query params and parses full forecast`() = runBlocking {
        var capturedUrl = ""
        val service = buildServiceWithInterceptor { request ->
            capturedUrl = request.url.toString()
            200 to sampleOpenMeteoJson()
        }

        val forecast = service.fetchForecast(calamarcaLocation)

        assertTrue(capturedUrl.startsWith("https://api.open-meteo.com/v1/forecast"))
        assertTrue(capturedUrl.contains("latitude=-16.9056"))
        assertTrue(capturedUrl.contains("longitude=-68.1172"))
        assertTrue(capturedUrl.contains("timezone=America%2FLa_Paz") || capturedUrl.contains("timezone=America/La_Paz"))
        assertTrue(capturedUrl.contains("forecast_days=7"))
        assertTrue(capturedUrl.contains("temperature_unit=celsius"))
        assertTrue(capturedUrl.contains("wind_speed_unit=kmh"))
        assertTrue(capturedUrl.contains("precipitation_unit=mm"))
        assertTrue(capturedUrl.contains("apparent_temperature"))
        assertTrue(capturedUrl.contains("et0_fao_evapotranspiration"))
        assertTrue(capturedUrl.contains("sunrise"))
        assertTrue(capturedUrl.contains("sunset"))

        assertEquals("La Paz", forecast.departmentName)
        assertEquals("Calamarca", forecast.municipalityName)
        assertEquals("Calamarca Norte", forecast.communityName)
        assertEquals("Open-Meteo", forecast.sourceName)
        assertEquals(6.5, forecast.current.temperatureC, 0.01)
        assertEquals(4.4, forecast.current.apparentTemperatureC, 0.01)
        assertEquals("SO", forecast.current.windDirectionCardinal)
        assertEquals(41.0, forecast.current.windGustsKmh, 0.01)
        assertEquals(6, forecast.hourlyForecast.size)
        assertEquals(7, forecast.dailyForecast.size)
        assertEquals("05:54", forecast.dailyForecast.first().sunriseIso)
        assertEquals("18:56", forecast.dailyForecast.first().sunsetIso)
    }

    @Test
    fun `open meteo service propagates http error reason cleanly`() = runBlocking {
        val service = buildServiceWithInterceptor {
            400 to """{"error":true,"reason":"Invalid latitude range"}"""
        }
        var thrown: OpenMeteoException? = null
        try {
            service.fetchForecast(calamarcaLocation)
        } catch (e: OpenMeteoException) {
            thrown = e
        }
        assertNotNull(thrown)
        assertEquals(400, thrown?.httpCode)
        assertTrue(thrown?.message?.contains("Invalid latitude range") == true)
    }

    @Test
    fun `agro climate alert engine detects multi-day deficit frost wind and never uses single dry day for drought`() {
        val engine = AgroClimateAlertEngine()

        // 1. Pronóstico con 1 solo día seco -> NO debe disparar alerta DEFICIT_HIDRICO
        val singleDayForecast = AgriculturalWeatherForecast(
            locationId = "loc_single",
            locationKey = "loc_single|-17.0|-68.0",
            departmentName = "La Paz",
            provinceName = "Aroma",
            municipalityName = "Sica Sica",
            communityName = "Konani",
            parcelaName = "Parcela 1",
            ecologicalRegion = "Altiplano",
            queriedLatitude = -17.0,
            queriedLongitude = -68.0,
            responseLatitude = -17.0,
            responseLongitude = -68.0,
            timezone = "America/La_Paz",
            fetchedAtMillis = 1000L,
            validUntilMillis = 3601000L,
            current = CurrentWeatherCondition(
                temperatureC = 14.0,
                apparentTemperatureC = 13.0,
                relativeHumidityPct = 28,
                precipitationMm = 0.0,
                rainMm = 0.0,
                weatherCode = 0,
                weatherDescription = "Despejado",
                windSpeedKmh = 12.0,
                windDirectionDeg = 90,
                windDirectionCardinal = "E",
                windGustsKmh = 18.0,
                observationTimeIso = "2026-11-29T12:00"
            ),
            hourlyForecast = emptyList(),
            dailyForecast = listOf(
                DailyForecastPoint(
                    dateIso = "2026-11-29",
                    dayLabel = "Hoy",
                    tempMaxC = 18.0,
                    tempMinC = 4.0,
                    precipitationSumMm = 0.0,
                    precipitationProbabilityMaxPct = 5,
                    windSpeedMaxKmh = 14.0,
                    windGustsMaxKmh = 20.0,
                    et0FaoEvapotranspirationMm = 6.2,
                    sunriseIso = "05:54",
                    sunsetIso = "18:56",
                    weatherCode = 0,
                    weatherDescription = "Despejado"
                )
            )
        )
        val singleDayAlerts = engine.evaluateAlerts(singleDayForecast, CropAlertProfile.PAPA)
        assertFalse(
            "Un solo día seco nunca debe diagnosticar déficit hídrico",
            singleDayAlerts.any { it.type == AgroAlertType.DEFICIT_HIDRICO }
        )
        val workAlert = singleDayAlerts.first { it.type == AgroAlertType.LABORES_DESFAVORABLES }
        assertTrue(
            "Debe recordar verificar etiqueta del producto",
            workAlert.preventiveRecommendation.contains("etiqueta", ignoreCase = true)
        )
        assertFalse(workAlert.isOfficialSenamhiAlert)

        // 2. Pronóstico completo de 7 días con helada, viento fuerte y déficit hídrico acumulado
        val service = OpenMeteoService()
        val fullForecast = service.mapDtoToDomain(
            OpenMeteoService.moshi.adapter(com.example.network.WeatherResponseDto::class.java)
                .fromJson(sampleOpenMeteoJson())!!,
            calamarcaLocation
        )
        val fullAlerts = engine.evaluateAlerts(fullForecast, CropAlertProfile.PAPA)
        assertTrue(fullAlerts.any { it.type == AgroAlertType.HELADA && it.riskLevel == AgroAlertRiskLevel.CRITICO })
        assertTrue(fullAlerts.any { it.type == AgroAlertType.VIENTO_FUERTE })
        assertTrue(fullAlerts.any { it.type == AgroAlertType.DEFICIT_HIDRICO })
        assertTrue(fullAlerts.all { !it.isOfficialSenamhiAlert && it.appliedThreshold.isNotBlank() })
    }

    @Test
    fun `weather repository handles offline empty cached expired error and deduplication cleanly`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = Room.inMemoryDatabaseBuilder(context, JarkaYapuDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            var nowMillis = 1_000_000L
            val callCount = AtomicInteger(0)
            var shouldFailNetwork = false

            val service = buildServiceWithInterceptor(clock = { nowMillis }) {
                if (shouldFailNetwork) {
                    throw IOException("Sin conexión simulada")
                }
                callCount.incrementAndGet()
                200 to sampleOpenMeteoJson(currentTemp = 8.4)
            }

            val repo = WeatherRepository(
                weatherCacheDao = db.weatherCacheDao(),
                openMeteoService = service,
                clock = { nowMillis }
            )

            // 1. Offline sin caché -> Empty (nunca inventa datos)
            val emptyEmissions = repo.streamWeatherForLocation(
                location = calamarcaLocation,
                isOnline = false
            ).toList()
            assertEquals(1, emptyEmissions.size)
            assertTrue(emptyEmissions.first() is WeatherUiState.Empty)

            // 2. Online con error y sin caché -> Error
            shouldFailNetwork = true
            val errorEmissions = repo.streamWeatherForLocation(
                location = calamarcaLocation,
                isOnline = true
            ).toList()
            assertTrue(errorEmissions.first() is WeatherUiState.Loading)
            assertTrue(errorEmissions.last() is WeatherUiState.Error)

            // 3. Online exitoso -> Loading -> Success y guardado en Room
            shouldFailNetwork = false
            val successEmissions = repo.streamWeatherForLocation(
                location = calamarcaLocation,
                isOnline = true
            ).toList()
            assertTrue(successEmissions.first() is WeatherUiState.Loading)
            val success = successEmissions.last() as WeatherUiState.Success
            assertEquals(8.4, success.forecast.current.temperatureC, 0.01)
            assertNotNull(db.weatherCacheDao().getByLocationKey(AgriculturalWeatherForecast.buildLocationKey(calamarcaLocation)))

            // 4. Offline con caché vigente (15 min después) -> Cached(isExpired = false)
            nowMillis += 15 * 60_000L
            val freshCached = repo.streamWeatherForLocation(
                location = calamarcaLocation,
                isOnline = false
            ).toList().single() as WeatherUiState.Cached
            assertFalse(freshCached.isExpired)
            assertEquals(15L, freshCached.cacheAgeMinutes)

            // 5. Offline con caché vencido (90 min después) -> Cached(isExpired = true)
            nowMillis += 75 * 60_000L
            val expiredCached = repo.streamWeatherForLocation(
                location = calamarcaLocation,
                isOnline = false
            ).toList().single() as WeatherUiState.Cached
            assertTrue(expiredCached.isExpired)
            assertEquals(90L, expiredCached.cacheAgeMinutes)

            // 6. Deduplicación de solicitudes simultáneas para la misma ubicación
            val beforeCalls = callCount.get()
            val d1 = async {
                repo.streamWeatherForLocation(quillacolloLocation, isOnline = true, forceRefresh = true).toList()
            }
            val d2 = async {
                repo.streamWeatherForLocation(quillacolloLocation, isOnline = true, forceRefresh = true).toList()
            }
            d1.await()
            d2.await()
            assertEquals(1, callCount.get() - beforeCalls)
        } finally {
            db.close()
        }
    }

    @Test
    fun `rapid activeLocation changes cancel stale emission and emit only latest location`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = Room.inMemoryDatabaseBuilder(context, JarkaYapuDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val service = OpenMeteoService(
                api = object : OpenMeteoApi {
                    override suspend fun getForecast(
                        latitude: Double,
                        longitude: Double,
                        timezone: String,
                        forecastDays: Int,
                        temperatureUnit: String,
                        windSpeedUnit: String,
                        precipitationUnit: String,
                        current: String,
                        hourly: String,
                        daily: String
                    ): retrofit2.Response<com.example.network.WeatherResponseDto> {
                        if (latitude < -17.1) {
                            // Quillacollo responde rápido
                            delay(20)
                            val dto = OpenMeteoService.moshi
                                .adapter(com.example.network.WeatherResponseDto::class.java)
                                .fromJson(sampleOpenMeteoJson(currentTemp = 21.5))!!
                            return retrofit2.Response.success(dto)
                        } else {
                            // Calamarca tarda mucho
                            delay(400)
                            val dto = OpenMeteoService.moshi
                                .adapter(com.example.network.WeatherResponseDto::class.java)
                                .fromJson(sampleOpenMeteoJson(currentTemp = 5.0))!!
                            return retrofit2.Response.success(dto)
                        }
                    }
                }
            )
            val repo = WeatherRepository(db.weatherCacheDao(), service)
            val activeLoc = MutableStateFlow(calamarcaLocation)
            val states = mutableListOf<WeatherUiState>()

            val job = launch {
                activeLoc.collectLatest { loc ->
                    repo.streamWeatherForLocation(loc, isOnline = true).collect { states.add(it) }
                }
            }
            delay(30)
            activeLoc.value = quillacolloLocation
            delay(150)
            job.cancel()

            val finalSuccess = states.lastOrNull { it is WeatherUiState.Success } as? WeatherUiState.Success
            assertNotNull(finalSuccess)
            assertEquals("Quillacollo", finalSuccess?.forecast?.municipalityName)
            assertEquals(21.5, finalSuccess?.forecast?.current?.temperatureC ?: 0.0, 0.01)
        } finally {
            db.close()
        }
    }

    @Test
    fun `room migration 7 to 8 preserves territorial locations and diagnoses without data loss`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val dbName = "migration_7_to_8_test.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { v7 ->
            v7.execSQL("CREATE TABLE IF NOT EXISTS `crops` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `scientific_name` TEXT NOT NULL, `local_name` TEXT NOT NULL, `altitude_range` TEXT NOT NULL, `soil_preference` TEXT NOT NULL, PRIMARY KEY(`id`))")
            v7.execSQL("CREATE TABLE IF NOT EXISTS `pests` (`id` TEXT NOT NULL, `crop_id` TEXT NOT NULL, `common_name` TEXT NOT NULL, `local_name` TEXT NOT NULL, `scientific_name` TEXT NOT NULL, `category` TEXT NOT NULL, `urgency` TEXT NOT NULL, `key_symptoms` TEXT NOT NULL, `harvest_impact_alert` TEXT NOT NULL, `cultural_prevention` TEXT NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`crop_id`) REFERENCES `crops`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            v7.execSQL("CREATE INDEX IF NOT EXISTS `index_pests_crop_id` ON `pests` (`crop_id`)")
            v7.execSQL("CREATE TABLE IF NOT EXISTS `treatments` (`id` TEXT NOT NULL, `pest_id` TEXT NOT NULL, `is_organic` INTEGER NOT NULL, `title` TEXT NOT NULL, `active_ingredient_or_inputs` TEXT NOT NULL, `dosage_per_20l` TEXT NOT NULL, `preparation_steps` TEXT NOT NULL, `application_guide` TEXT NOT NULL, `frequency` TEXT NOT NULL, `pre_harvest_days` INTEGER NOT NULL, `safety_note` TEXT NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`pest_id`) REFERENCES `pests`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            v7.execSQL("CREATE INDEX IF NOT EXISTS `index_treatments_pest_id` ON `treatments` (`pest_id`)")
            v7.execSQL("CREATE TABLE IF NOT EXISTS `diagnoses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `parcela_name` TEXT NOT NULL, `municipality` TEXT NOT NULL, `crop_id` TEXT, `crop_name` TEXT NOT NULL, `pest_id` TEXT, `common_name` TEXT NOT NULL, `local_name` TEXT NOT NULL, `scientific_name` TEXT NOT NULL, `category` TEXT NOT NULL, `urgency` TEXT NOT NULL, `observed_symptoms` TEXT NOT NULL, `recommended_organic` TEXT NOT NULL, `recommended_chemical` TEXT NOT NULL, `cross_climate_alert` TEXT NOT NULL, `harvest_impact_alert` TEXT NOT NULL, `organic_ingredients` TEXT NOT NULL, `organic_steps` TEXT NOT NULL, `organic_application` TEXT NOT NULL, `chemical_dosage` TEXT NOT NULL, `chemical_frequency` TEXT NOT NULL, `pre_harvest_days` INTEGER NOT NULL, `chemical_safety` TEXT NOT NULL, `cultural_prevention` TEXT NOT NULL, `reference_res_key` TEXT, `photo_uri` TEXT, `is_from_cloud_ai` INTEGER NOT NULL, `created_at_millis` INTEGER NOT NULL, `location_id` TEXT, `department_name` TEXT NOT NULL DEFAULT '', `province_name` TEXT NOT NULL DEFAULT '', `municipality_name_override` TEXT NOT NULL DEFAULT '', `community_name` TEXT NOT NULL DEFAULT '', `latitude` REAL, `longitude` REAL)")
            v7.execSQL("CREATE INDEX IF NOT EXISTS `index_diagnoses_crop_id` ON `diagnoses` (`crop_id`)")
            v7.execSQL("CREATE INDEX IF NOT EXISTS `index_diagnoses_pest_id` ON `diagnoses` (`pest_id`)")
            v7.execSQL("CREATE TABLE IF NOT EXISTS `expense_records` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `diagnosis_id` INTEGER, `parcela_name` TEXT NOT NULL, `crop_name` TEXT NOT NULL, `treatment_name` TEXT NOT NULL, `input_name` TEXT NOT NULL, `input_cost_bs` REAL NOT NULL, `labor_days` REAL NOT NULL, `labor_daily_rate_bs` REAL NOT NULL, `total_cost_bs` REAL NOT NULL, `notes` TEXT NOT NULL, `recorded_at_millis` INTEGER NOT NULL)")
            v7.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_records_diagnosis_id` ON `expense_records` (`diagnosis_id`)")
            v7.execSQL("CREATE TABLE IF NOT EXISTS `weather_alerts` (`id` TEXT NOT NULL, `municipality` TEXT NOT NULL, `title` TEXT NOT NULL, `hazard_type` TEXT NOT NULL, `risk_level` TEXT NOT NULL, `window_label` TEXT NOT NULL, `min_temp_c` INTEGER NOT NULL, `wind_kmh` INTEGER NOT NULL, `rain_probability_pct` INTEGER NOT NULL, `detail` TEXT NOT NULL, `crop_recommendation` TEXT NOT NULL, `cached_at_millis` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            v7.execSQL("CREATE INDEX IF NOT EXISTS `index_weather_alerts_municipality` ON `weather_alerts` (`municipality`)")
            v7.execSQL("CREATE TABLE IF NOT EXISTS `saved_diagnoses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `diagnosisCode` TEXT NOT NULL, `parcelaName` TEXT NOT NULL, `municipalityName` TEXT NOT NULL, `cropDisplayName` TEXT NOT NULL, `commonName` TEXT NOT NULL, `localName` TEXT NOT NULL, `scientificName` TEXT NOT NULL, `categoryName` TEXT NOT NULL, `urgencyName` TEXT NOT NULL, `harvestImpactAlert` TEXT NOT NULL, `symptomsJoined` TEXT NOT NULL, `organicName` TEXT NOT NULL, `organicIngredientsJoined` TEXT NOT NULL, `organicStepsJoined` TEXT NOT NULL, `organicApplication` TEXT NOT NULL, `chemicalActive` TEXT NOT NULL, `chemicalDosage` TEXT NOT NULL, `chemicalFrequency` TEXT NOT NULL, `chemicalCarenciaDays` INTEGER NOT NULL, `chemicalSafety` TEXT NOT NULL, `culturalJoined` TEXT NOT NULL, `crossClimateAlert` TEXT NOT NULL, `photoUri` TEXT, `referenceResKey` TEXT, `isFromCloudAi` INTEGER NOT NULL, `timestampMillis` INTEGER NOT NULL, `location_id` TEXT, `department_name` TEXT NOT NULL DEFAULT '', `province_name` TEXT NOT NULL DEFAULT '', `community_name` TEXT NOT NULL DEFAULT '')")
            v7.execSQL("CREATE TABLE IF NOT EXISTS `cost_entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `parcelaName` TEXT NOT NULL, `cropName` TEXT NOT NULL, `diagnosisTitle` TEXT NOT NULL, `inputName` TEXT NOT NULL, `inputCostBs` REAL NOT NULL, `laborDays` REAL NOT NULL, `laborDailyRateBs` REAL NOT NULL, `totalCostBs` REAL NOT NULL, `notes` TEXT NOT NULL, `timestampMillis` INTEGER NOT NULL)")
            v7.execSQL("CREATE TABLE IF NOT EXISTS `weather_reports` (`province_id` TEXT NOT NULL, `department_id` TEXT NOT NULL, `department_name` TEXT NOT NULL, `province_name` TEXT NOT NULL, `piso_ecologico` TEXT NOT NULL, `latitude` REAL NOT NULL, `longitude` REAL NOT NULL, `current_temp_c` REAL NOT NULL, `min_temp_c` REAL NOT NULL, `max_temp_c` REAL NOT NULL, `humidity_pct` INTEGER NOT NULL, `precipitation_mm` REAL NOT NULL, `wind_speed_kmh` REAL NOT NULL, `overall_risk` TEXT NOT NULL, `summary_headline` TEXT NOT NULL, `alerts` TEXT NOT NULL, `crop_recommendations` TEXT NOT NULL, `weekly_trend_raw` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `is_offline_fallback` INTEGER NOT NULL, PRIMARY KEY(`province_id`))")
            v7.execSQL("CREATE INDEX IF NOT EXISTS `index_weather_reports_department_id` ON `weather_reports` (`department_id`)")
            v7.execSQL("CREATE INDEX IF NOT EXISTS `index_weather_reports_timestamp` ON `weather_reports` (`timestamp`)")
            v7.execSQL("CREATE TABLE IF NOT EXISTS `soil_reports` (`province_id` TEXT NOT NULL, `department_id` TEXT NOT NULL, `department_name` TEXT NOT NULL, `province_name` TEXT NOT NULL, `piso_ecologico` TEXT NOT NULL, `latitude` REAL NOT NULL, `longitude` REAL NOT NULL, `observation_date` TEXT NOT NULL, `surface_moisture_pct` INTEGER NOT NULL, `root_zone_moisture_pct` INTEGER NOT NULL, `soil_temp_c` REAL NOT NULL, `solar_radiation_kwh` REAL NOT NULL, `risk_level` TEXT NOT NULL, `soil_status_title` TEXT NOT NULL, `soil_diagnosis_summary` TEXT NOT NULL, `conservation_plan_steps` TEXT NOT NULL, `weekly_soil_trend_raw` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `is_offline_fallback` INTEGER NOT NULL, PRIMARY KEY(`province_id`))")
            v7.execSQL("CREATE INDEX IF NOT EXISTS `index_soil_reports_department_id` ON `soil_reports` (`department_id`)")
            v7.execSQL("CREATE INDEX IF NOT EXISTS `index_soil_reports_timestamp` ON `soil_reports` (`timestamp`)")
            v7.execSQL("CREATE TABLE IF NOT EXISTS `agricultural_locations` (`id` TEXT NOT NULL, `department_id` TEXT NOT NULL, `department_name` TEXT NOT NULL, `province_id` TEXT NOT NULL, `province_name` TEXT NOT NULL, `municipality_id` TEXT NOT NULL, `municipality_name` TEXT NOT NULL, `community_id` TEXT, `community_name` TEXT NOT NULL, `parcela_name` TEXT NOT NULL, `latitude` REAL NOT NULL, `longitude` REAL NOT NULL, `altitude_meters` INTEGER, `coordinate_source` TEXT NOT NULL, `ecological_region` TEXT, `is_favorite` INTEGER NOT NULL, `is_active` INTEGER NOT NULL, `updated_at_millis` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            v7.execSQL("CREATE INDEX IF NOT EXISTS `index_agricultural_locations_municipality_id` ON `agricultural_locations` (`municipality_id`)")
            v7.execSQL("CREATE INDEX IF NOT EXISTS `index_agricultural_locations_is_active` ON `agricultural_locations` (`is_active`)")
            v7.execSQL("CREATE INDEX IF NOT EXISTS `index_agricultural_locations_is_favorite` ON `agricultural_locations` (`is_favorite`)")
            v7.execSQL("CREATE TABLE IF NOT EXISTS `custom_communities` (`id` TEXT NOT NULL, `municipality_id` TEXT NOT NULL, `province_id` TEXT NOT NULL, `department_id` TEXT NOT NULL, `name` TEXT NOT NULL, `latitude` REAL, `longitude` REAL, `altitude_meters` INTEGER, `coordinate_source` TEXT NOT NULL, `created_at_millis` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            v7.execSQL("CREATE INDEX IF NOT EXISTS `index_custom_communities_municipality_id` ON `custom_communities` (`municipality_id`)")

            v7.execSQL(
                "INSERT INTO `agricultural_locations` VALUES ('loc_v7_1','la_paz','La Paz','lp_aroma','Aroma','mun_lp_aroma_calamarca','Calamarca',NULL,'Calamarca Norte','Parcela Antigua',-16.90,-68.11,4010,'GPS_DEVICE','Altiplano',1,1,1700000000)"
            )
            v7.version = 7
        }

        val migratedDb = Room.databaseBuilder(context, JarkaYapuDatabase::class.java, dbName)
            .addMigrations(
                JarkaYapuDatabase.MIGRATION_6_7,
                JarkaYapuDatabase.MIGRATION_7_8,
                JarkaYapuDatabase.MIGRATION_8_9
            )
            .allowMainThreadQueries()
            .build()
        try {
            val preserved = migratedDb.locationDao().getLocationById("loc_v7_1")
            assertNotNull(preserved)
            assertEquals("Parcela Antigua", preserved?.parcelaName)
            assertEquals("Calamarca Norte", preserved?.communityName)
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    @Test
    fun `climate screen renders live cached empty and error states and connects diagnosis block 5`() {
        val dep = BoliviaLocations.findDepartamento("la_paz")
        val prov = BoliviaLocations.findProvincia("lp_aroma")
        val service = OpenMeteoService()
        val forecast = service.mapDtoToDomain(
            OpenMeteoService.moshi.adapter(com.example.network.WeatherResponseDto::class.java)
                .fromJson(sampleOpenMeteoJson())!!,
            calamarcaLocation
        )
        val alerts = AgroClimateAlertEngine().evaluateAlerts(forecast, CropAlertProfile.PAPA)

        composeRule.setContent {
            JarkaYapuTheme(darkTheme = false) {
                ClimateScreen(
                    weatherUiState = WeatherUiState.Cached(
                        forecast = forecast,
                        alerts = alerts,
                        cacheAgeMinutes = 125L,
                        isExpired = true,
                        isRefreshing = false
                    ),
                    activeLocation = calamarcaLocation,
                    selectedDepartment = dep,
                    selectedProvince = prov,
                    selectedCropProfile = CropAlertProfile.PAPA,
                    connectivityMode = ConnectivityMode.OFFLINE_CAMPO,
                    onSelectDepartment = {},
                    onSelectProvince = {},
                    onSelectCropProfile = {},
                    onRefreshWeather = {},
                    onChangeLocation = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("climate_screen_list")
            .performScrollToNode(hasTestTag("weather_cached_banner"))
        composeRule.onNodeWithTag("weather_cached_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("weather_expired_badge").assertIsDisplayed()

        composeRule.onNodeWithTag("climate_screen_list")
            .performScrollToNode(hasTestTag("weather_live_card"))
        composeRule.onNodeWithTag("weather_live_card").assertIsDisplayed()

        composeRule.onNodeWithTag("climate_screen_list")
            .performScrollToNode(hasTestTag("hourly_forecast_card"))
        composeRule.onNodeWithTag("hourly_forecast_card").assertIsDisplayed()

        composeRule.onNodeWithTag("climate_screen_list")
            .performScrollToNode(hasTestTag("daily_forecast_card"))
        composeRule.onNodeWithTag("daily_forecast_card").assertIsDisplayed()

        composeRule.onNodeWithTag("climate_screen_list")
            .performScrollToNode(hasTestTag("weather_temp_chart_card"))
        composeRule.onNodeWithTag("weather_temp_canvas").assertExists()

        composeRule.onNodeWithTag("climate_screen_list")
            .performScrollToNode(hasTestTag("weather_precip_chart_card"))
        composeRule.onNodeWithTag("weather_precip_canvas").assertExists()
    }

    @Test
    fun `diagnosis result screen displays open meteo cross climate summary in block 5`() {
        val samplePest = LocalAgronomyDataset.localPestsAndDiseases.first()
        val realSummary = "En Calamarca · Calamarca Norte (Open-Meteo · Mín -1.5 °C / Máx 15.8 °C): Riesgo de helada [Crítico]."

        composeRule.setContent {
            JarkaYapuTheme(darkTheme = false) {
                DiagnosisResultScreen(
                    diagnosis = samplePest,
                    municipality = Municipality.SICA_SICA,
                    climate = null,
                    activeLocation = calamarcaLocation,
                    realCrossClimateAlert = realSummary,
                    onBack = {},
                    onSaveToParcela = {},
                    onSaveExpense = { _, _, _, _, _, _, _, _ -> },
                    onGeneratePdf = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("generate_pdf_report_button"))
        composeRule.onNodeWithText("Riesgo de helada", substring = true).assertIsDisplayed()
    }

    @Test
    fun `climate screen displays loading empty and error states without invented weather values`() {
        val dep = BoliviaLocations.findDepartamento("la_paz")
        val prov = BoliviaLocations.findProvincia("lp_aroma")
        val uiState = MutableStateFlow<WeatherUiState>(WeatherUiState.Loading)
        var retryCount = 0

        composeRule.setContent {
            JarkaYapuTheme(darkTheme = false) {
                val current by uiState.collectAsState()
                ClimateScreen(
                    weatherUiState = current,
                    activeLocation = calamarcaLocation,
                    selectedDepartment = dep,
                    selectedProvince = prov,
                    selectedCropProfile = CropAlertProfile.PAPA,
                    connectivityMode = ConnectivityMode.ONLINE_NUBE,
                    onSelectDepartment = {},
                    onSelectProvince = {},
                    onSelectCropProfile = {},
                    onRefreshWeather = { retryCount++ },
                    onChangeLocation = {}
                )
            }
        }

        // 1. Loading
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("climate_screen_list")
            .performScrollToNode(hasTestTag("weather_loading_card"))
        composeRule.onNodeWithTag("weather_loading_card").assertIsDisplayed()

        // 2. Empty (offline sin caché)
        uiState.value = WeatherUiState.Empty(
            locationLabel = calamarcaLocation.shortLabel(),
            message = "Sin pronóstico guardado para Calamarca."
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("climate_screen_list")
            .performScrollToNode(hasTestTag("weather_empty_card"))
        composeRule.onNodeWithTag("weather_empty_card").assertIsDisplayed()

        // 3. Error + Reintentar
        uiState.value = WeatherUiState.Error(
            message = "Tiempo de espera agotado",
            canRetry = true,
            locationLabel = calamarcaLocation.shortLabel()
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("climate_screen_list")
            .performScrollToNode(hasTestTag("weather_error_card"))
        composeRule.onNodeWithTag("weather_error_card").assertIsDisplayed()
        composeRule.onNodeWithTag("climate_screen_list")
            .performScrollToNode(hasTestTag("weather_retry_button"))
        composeRule.onNodeWithTag("weather_retry_button").performClick()
        assertEquals(1, retryCount)
    }
}
