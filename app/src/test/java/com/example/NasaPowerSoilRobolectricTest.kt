package com.example

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.BoliviaLocations
import com.example.data.local.JarkaYapuDatabase
import com.example.data.repository.NasaPowerRepository
import com.example.domain.SoilConservationEngine
import com.example.model.AgriculturalLocation
import com.example.model.ConnectivityMode
import com.example.model.CoordinateSource
import com.example.model.MoistureTrend
import com.example.model.NasaPowerPeriod
import com.example.model.ParcelSlopeLevel
import com.example.model.PhenologicalStage
import com.example.model.SoilConsultationContext
import com.example.model.SoilCropOption
import com.example.model.SoilUiState
import com.example.model.UrgencyLevel
import com.example.network.NasaPowerException
import com.example.network.NasaPowerService
import com.example.ui.screens.SoilConservationScreen
import com.example.ui.theme.JarkaYapuTheme
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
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
import org.junit.Assert.assertNull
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
class NasaPowerSoilRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val patacamayaLocation = AgriculturalLocation(
        id = "loc_patacamaya_nasa",
        departmentId = "la_paz",
        departmentName = "La Paz",
        provinceId = "lp_aroma",
        provinceName = "Aroma",
        municipalityId = "mun_lp_aroma_patacamaya",
        municipalityName = "Patacamaya",
        communityName = "Chiarumani",
        parcelaName = "Parcela Quinua Norte",
        latitude = -17.2356,
        longitude = -67.9214,
        altitudeMeters = 3789,
        coordinateSource = CoordinateSource.GPS_DEVICE,
        ecologicalRegion = "Altiplano"
    )

    private val coroicoYungasLocation = AgriculturalLocation(
        id = "loc_coroico_yungas",
        departmentId = "la_paz",
        departmentName = "La Paz",
        provinceId = "lp_nor_yungas",
        provinceName = "Nor Yungas",
        municipalityId = "mun_lp_coroico",
        municipalityName = "Coroico",
        communityName = "Cruz Loma",
        parcelaName = "Parcela Café Ladera",
        latitude = -16.1889,
        longitude = -67.7272,
        altitudeMeters = 1750,
        coordinateSource = CoordinateSource.CATALOG_MUNICIPAL,
        ecologicalRegion = "Yungas"
    )

    private fun sampleNasaPowerJson(
        solarUnits: String = "MJ/m^2/day",
        fillValue: Double = -999.0,
        includeMiddleMissingDay: Boolean = true
    ): String {
        val midGwet = if (includeMiddleMissingDay) fillValue else 0.28
        val midPrecip = if (includeMiddleMissingDay) fillValue else 1.4
        return """
            {
              "type": "Feature",
              "geometry": { "type": "Point", "coordinates": [-67.92, -17.24, 3810.0] },
              "header": {
                "title": "NASA/POWER CERES/MERRA2 Native Resolution Daily Data",
                "fill_value": $fillValue,
                "start": "20261115",
                "end": "20261129",
                "time_standard": "LST"
              },
              "parameters": {
                "GWETTOP": { "units": "dimensionless", "longname": "Surface Soil Wetness" },
                "GWETROOT": { "units": "dimensionless", "longname": "Root Zone Soil Wetness" },
                "TS": { "units": "C", "longname": "Earth Skin Temperature" },
                "ALLSKY_SFC_SW_DWN": { "units": "$solarUnits", "longname": "All Sky Surface Shortwave Downward Irradiance" },
                "PRECTOTCORR": { "units": "mm/day", "longname": "Precipitation Corrected" },
                "T2M": { "units": "C", "longname": "Temperature at 2 Meters" },
                "RH2M": { "units": "%", "longname": "Relative Humidity at 2 Meters" }
              },
              "properties": {
                "parameter": {
                  "GWETTOP": {
                    "20261120": 0.34,
                    "20261121": 0.31,
                    "20261122": $midGwet,
                    "20261123": 0.25,
                    "20261124": 0.22,
                    "20261125": 0.20,
                    "20261126": $fillValue,
                    "20261127": $fillValue
                  },
                  "GWETROOT": {
                    "20261120": 0.42,
                    "20261121": 0.40,
                    "20261122": 0.38,
                    "20261123": 0.35,
                    "20261124": 0.33,
                    "20261125": 0.31,
                    "20261126": $fillValue,
                    "20261127": $fillValue
                  },
                  "TS": {
                    "20261120": 13.5,
                    "20261121": 14.0,
                    "20261122": $fillValue,
                    "20261123": 14.8,
                    "20261124": 15.2,
                    "20261125": 15.6,
                    "20261126": $fillValue,
                    "20261127": $fillValue
                  },
                  "ALLSKY_SFC_SW_DWN": {
                    "20261120": ${if (solarUnits.contains("MJ")) 21.6 else 6.0},
                    "20261121": ${if (solarUnits.contains("MJ")) 22.32 else 6.2},
                    "20261122": $fillValue,
                    "20261123": ${if (solarUnits.contains("MJ")) 20.88 else 5.8},
                    "20261124": ${if (solarUnits.contains("MJ")) 23.04 else 6.4},
                    "20261125": ${if (solarUnits.contains("MJ")) 21.6 else 6.0},
                    "20261126": $fillValue,
                    "20261127": $fillValue
                  },
                  "PRECTOTCORR": {
                    "20261120": 2.5,
                    "20261121": 0.0,
                    "20261122": $midPrecip,
                    "20261123": 0.0,
                    "20261124": 1.5,
                    "20261125": 0.0,
                    "20261126": $fillValue,
                    "20261127": $fillValue
                  },
                  "T2M": {
                    "20261120": 9.8,
                    "20261121": 10.1,
                    "20261122": 10.4,
                    "20261123": 10.6,
                    "20261124": 11.0,
                    "20261125": 11.2,
                    "20261126": $fillValue,
                    "20261127": $fillValue
                  },
                  "RH2M": {
                    "20261120": 54.0,
                    "20261121": 50.0,
                    "20261122": 46.0,
                    "20261123": 42.0,
                    "20261124": 39.0,
                    "20261125": 38.0,
                    "20261126": $fillValue,
                    "20261127": $fillValue
                  }
                }
              }
            }
        """.trimIndent()
    }

    private fun buildServiceWithInterceptor(
        clock: () -> Long = { 1_796_000_000_000L },
        handler: (okhttp3.Request) -> Pair<Int, String>
    ): NasaPowerService {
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
        return NasaPowerService(
            api = NasaPowerService.createDefaultApi(client = client),
            clock = clock
        )
    }

    @Test
    fun `nasa power service builds valid request handles fill_value without zeroing and reads metadata units`() = runBlocking {
        var capturedUrl = ""
        val service = buildServiceWithInterceptor { request ->
            capturedUrl = request.url.toString()
            200 to sampleNasaPowerJson(solarUnits = "MJ/m^2/day", fillValue = -999.0, includeMiddleMissingDay = true)
        }

        val series = service.fetchHistoricalSeries(patacamayaLocation, NasaPowerPeriod.DAYS_7)

        assertTrue(capturedUrl.startsWith("https://power.larc.nasa.gov/api/temporal/daily/point"))
        assertTrue(capturedUrl.contains("community=AG"))
        assertTrue(capturedUrl.contains("format=JSON"))
        assertTrue(capturedUrl.contains("time-standard=LST"))
        assertTrue(capturedUrl.contains("latitude=-17.2356"))
        assertTrue(capturedUrl.contains("longitude=-67.9214"))
        assertTrue(capturedUrl.contains("GWETTOP"))
        assertTrue(capturedUrl.contains("GWETROOT"))
        assertTrue(capturedUrl.contains("PRECTOTCORR"))
        assertTrue(capturedUrl.contains("ALLSKY_SFC_SW_DWN"))

        // Debe recortar 2026-11-26 y 2026-11-27 (retardo de publicación con -999.0) y dejar 2026-11-25 como último dato publicado
        assertEquals("2026-11-25", series.latestObservationDateIso)
        assertEquals(6, series.dailyPoints.size)

        // El día faltante 2026-11-22 DEBE permanecer null (nunca convertido a 0.0)
        val missingDay = series.dailyPoints.first { it.dateIso == "2026-11-22" }
        assertNull(missingDay.gwetTopRatio)
        assertNull(missingDay.surfaceTempC)
        assertNull(missingDay.precipitationMm)
        assertNull(missingDay.solarRadiationKwh)

        // Estadísticas válidas: 5 valores válidos de GWETTOP (34,31,25,22,20 => prom 26.4%, mín 20, máx 34)
        assertEquals(5, series.gwetTopSummary.validCount)
        assertEquals(1, series.gwetTopSummary.missingCount)
        assertEquals(20.0, series.gwetTopSummary.latestValue ?: 0.0, 0.01)
        assertEquals(26.4, series.gwetTopSummary.averageValue ?: 0.0, 0.01)
        assertEquals(MoistureTrend.BAJANDO, series.moistureTrend)

        // Precipitación acumulada (2.5 + 0.0 + 0.0 + 1.5 + 0.0 = 4.0 mm)
        assertEquals(4.0, series.precipitationSummary.accumulatedValue ?: 0.0, 0.01)

        // Radiación leída en MJ/m^2/day y convertida a kWh/m^2/day (21.6/3.6 = 6.0)
        assertTrue(series.solarRadiationSummary.units.contains("MJ/m^2/day"))
        assertEquals(6.0, series.solarRadiationSummary.latestValue ?: 0.0, 0.05)

        // También verifica unidades nativas en kWh/m^2/day sin doble división y fill_value personalizado (-99.0)
        val serviceKwh = buildServiceWithInterceptor {
            200 to sampleNasaPowerJson(solarUnits = "kWh/m^2/day", fillValue = -99.0, includeMiddleMissingDay = false)
        }
        val kwhSeries = serviceKwh.fetchHistoricalSeries(patacamayaLocation, NasaPowerPeriod.DAYS_7)
        assertEquals(6.0, kwhSeries.solarRadiationSummary.latestValue ?: 0.0, 0.05)
        assertEquals(-99.0, kwhSeries.fillValueUsed, 0.01)
    }

    @Test
    fun `nasa power service propagates http error and rejects all-missing payload`() = runBlocking {
        val errorService = buildServiceWithInterceptor {
            422 to """{"messages":["Invalid date window beyond archive"]}"""
        }
        var httpThrown: NasaPowerException? = null
        try {
            errorService.fetchHistoricalSeries(patacamayaLocation, NasaPowerPeriod.DAYS_30)
        } catch (e: NasaPowerException) {
            httpThrown = e
        }
        assertNotNull(httpThrown)
        assertEquals(422, httpThrown?.httpCode)
        assertTrue(httpThrown?.message?.contains("Invalid date window") == true)

        val emptyFillJson = """
            {
              "header": { "fill_value": -999.0 },
              "properties": {
                "parameter": {
                  "GWETTOP": { "20261124": -999.0, "20261125": -999.0 }
                }
              }
            }
        """.trimIndent()
        val missingOnlyService = buildServiceWithInterceptor { 200 to emptyFillJson }
        var missingThrown: NasaPowerException? = null
        try {
            missingOnlyService.fetchHistoricalSeries(patacamayaLocation, NasaPowerPeriod.DAYS_7)
        } catch (e: NasaPowerException) {
            missingThrown = e
        }
        assertNotNull(missingThrown)
        assertTrue(missingThrown?.message?.contains("fill_value") == true)
    }

    @Test
    fun `nasa power repository caches per cell and period avoids duplicate calls and handles offline states`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = Room.inMemoryDatabaseBuilder(context, JarkaYapuDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            var nowMillis = 10_000_000L
            val callCount = AtomicInteger(0)
            var shouldFail = false

            val service = buildServiceWithInterceptor(clock = { nowMillis }) {
                if (shouldFail) throw IOException("Sin conexión simulada")
                callCount.incrementAndGet()
                200 to sampleNasaPowerJson()
            }
            val repo = NasaPowerRepository(
                nasaPowerCacheDao = db.nasaPowerCacheDao(),
                nasaPowerService = service,
                clock = { nowMillis }
            )

            // 1. Offline sin caché -> Empty (nunca inventa datos)
            val emptyList = repo.streamSoilSeriesForLocation(
                location = patacamayaLocation,
                period = NasaPowerPeriod.DAYS_30,
                isOnline = false
            ).toList()
            assertEquals(1, emptyList.size)
            assertTrue(emptyList.first() is SoilUiState.Empty)

            // 2. Online con error -> Loading -> Error
            shouldFail = true
            val errorList = repo.streamSoilSeriesForLocation(
                location = patacamayaLocation,
                period = NasaPowerPeriod.DAYS_30,
                isOnline = true
            ).toList()
            assertTrue(errorList.first() is SoilUiState.Loading)
            assertTrue(errorList.last() is SoilUiState.Error)

            // 3. Online exitoso -> guarda en Room (1 llamada)
            shouldFail = false
            val successList = repo.streamSoilSeriesForLocation(
                location = patacamayaLocation,
                period = NasaPowerPeriod.DAYS_30,
                isOnline = true
            ).toList()
            assertTrue(successList.last() is SoilUiState.Success)
            assertEquals(1, callCount.get())

            // 4. Misma celda y período 2h después sin forceRefresh -> usa caché vigente sin nueva consulta de red
            nowMillis += 2 * 60 * 60_000L
            val cachedFreshList = repo.streamSoilSeriesForLocation(
                location = patacamayaLocation,
                period = NasaPowerPeriod.DAYS_30,
                isOnline = true,
                forceRefresh = false
            ).toList()
            val cachedFresh = cachedFreshList.single() as SoilUiState.Cached
            assertFalse(cachedFresh.isStale)
            assertFalse(cachedFresh.isRefreshing)
            assertEquals(120L, cachedFresh.cacheAgeMinutes)
            assertEquals(1, callCount.get()) // NO repitió llamada

            // 5. Cambiar período a 90 días sí consulta nueva clave en red
            repo.streamSoilSeriesForLocation(
                location = patacamayaLocation,
                period = NasaPowerPeriod.DAYS_90,
                isOnline = true
            ).toList()
            assertEquals(2, callCount.get())

            // 6. Deduplicación de solicitudes concurrentes para misma ubicación/período (Coroico 7d)
            val before = callCount.get()
            val d1 = async {
                repo.streamSoilSeriesForLocation(coroicoYungasLocation, NasaPowerPeriod.DAYS_7, isOnline = true).toList()
            }
            val d2 = async {
                repo.streamSoilSeriesForLocation(coroicoYungasLocation, NasaPowerPeriod.DAYS_7, isOnline = true).toList()
            }
            d1.await()
            d2.await()
            assertEquals(1, callCount.get() - before)

            // 7. Caché vencido + fallo de red -> conserva última descarga con advertencia
            nowMillis += 14 * 60 * 60_000L
            shouldFail = true
            val staleFailList = repo.streamSoilSeriesForLocation(
                location = patacamayaLocation,
                period = NasaPowerPeriod.DAYS_30,
                isOnline = true
            ).toList()
            val recovered = staleFailList.last() as SoilUiState.Cached
            assertTrue(recovered.isStale)
            assertNotNull(recovered.refreshErrorMessage)
        } finally {
            db.close()
        }
    }

    @Test
    fun `soil conservation engine adapts to ecological zones slope observations and enforces scientific warnings`() {
        val service = buildServiceWithInterceptor { 200 to sampleNasaPowerJson() }
        val series = runBlocking { service.fetchHistoricalSeries(patacamayaLocation, NasaPowerPeriod.DAYS_30) }
        val engine = SoilConservationEngine()

        // Altiplano seco con observación de costra y pendiente moderada
        val altiplanoReport = engine.evaluate(
            series = series,
            location = patacamayaLocation,
            context = SoilConsultationContext(
                crop = SoilCropOption.QUINUA,
                phenologicalStage = PhenologicalStage.CRECIMIENTO_VEGETATIVO,
                slopeLevel = ParcelSlopeLevel.MODERADA_12_25,
                farmerObservation = "Suelo con costra superficial y erosión por viento"
            )
        )
        assertEquals(UrgencyLevel.ALTO, altiplanoReport.riskLevel)
        assertTrue(altiplanoReport.ecologicalZoneLabel.contains("Altiplano", ignoreCase = true))
        assertTrue(altiplanoReport.recommendations.any { it.title.contains("thola", ignoreCase = true) })
        assertTrue(altiplanoReport.recommendations.any { it.title.contains("encostrado", ignoreCase = true) })
        assertTrue(altiplanoReport.scientificWarnings.any { it.contains("laboratorio", ignoreCase = true) })
        assertTrue(altiplanoReport.scientificWarnings.any { it.contains("pH", ignoreCase = true) })
        assertTrue(altiplanoReport.scientificWarnings.any { it.contains("NDVI", ignoreCase = true) })

        // Yungas con pendiente fuerte -> adapta a Yungas
        val yungasReport = engine.evaluate(
            series = series,
            location = coroicoYungasLocation,
            context = SoilConsultationContext(
                crop = SoilCropOption.CAFE_CITRICOS,
                phenologicalStage = PhenologicalStage.FLORACION_LLENADO,
                slopeLevel = ParcelSlopeLevel.FUERTE_MAS_25
            )
        )
        assertTrue(yungasReport.ecologicalZoneLabel.contains("Yungas", ignoreCase = true))
        assertTrue(yungasReport.recommendations.any { it.actionSteps.any { s -> s.contains("vetiver", ignoreCase = true) } })
    }

    @Test
    fun `room migration 8 to 9 preserves weather cache and creates nasa_power_cache table`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val dbName = "migration_8_to_9_test.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { v8 ->
            v8.execSQL("CREATE TABLE IF NOT EXISTS `crops` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `scientific_name` TEXT NOT NULL, `local_name` TEXT NOT NULL, `altitude_range` TEXT NOT NULL, `soil_preference` TEXT NOT NULL, PRIMARY KEY(`id`))")
            v8.execSQL("CREATE TABLE IF NOT EXISTS `pests` (`id` TEXT NOT NULL, `crop_id` TEXT NOT NULL, `common_name` TEXT NOT NULL, `local_name` TEXT NOT NULL, `scientific_name` TEXT NOT NULL, `category` TEXT NOT NULL, `urgency` TEXT NOT NULL, `key_symptoms` TEXT NOT NULL, `harvest_impact_alert` TEXT NOT NULL, `cultural_prevention` TEXT NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`crop_id`) REFERENCES `crops`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            v8.execSQL("CREATE INDEX IF NOT EXISTS `index_pests_crop_id` ON `pests` (`crop_id`)")
            v8.execSQL("CREATE TABLE IF NOT EXISTS `treatments` (`id` TEXT NOT NULL, `pest_id` TEXT NOT NULL, `is_organic` INTEGER NOT NULL, `title` TEXT NOT NULL, `active_ingredient_or_inputs` TEXT NOT NULL, `dosage_per_20l` TEXT NOT NULL, `preparation_steps` TEXT NOT NULL, `application_guide` TEXT NOT NULL, `frequency` TEXT NOT NULL, `pre_harvest_days` INTEGER NOT NULL, `safety_note` TEXT NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`pest_id`) REFERENCES `pests`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
            v8.execSQL("CREATE INDEX IF NOT EXISTS `index_treatments_pest_id` ON `treatments` (`pest_id`)")
            v8.execSQL("CREATE TABLE IF NOT EXISTS `diagnoses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `parcela_name` TEXT NOT NULL, `municipality` TEXT NOT NULL, `crop_id` TEXT, `crop_name` TEXT NOT NULL, `pest_id` TEXT, `common_name` TEXT NOT NULL, `local_name` TEXT NOT NULL, `scientific_name` TEXT NOT NULL, `category` TEXT NOT NULL, `urgency` TEXT NOT NULL, `observed_symptoms` TEXT NOT NULL, `recommended_organic` TEXT NOT NULL, `recommended_chemical` TEXT NOT NULL, `cross_climate_alert` TEXT NOT NULL, `harvest_impact_alert` TEXT NOT NULL, `organic_ingredients` TEXT NOT NULL, `organic_steps` TEXT NOT NULL, `organic_application` TEXT NOT NULL, `chemical_dosage` TEXT NOT NULL, `chemical_frequency` TEXT NOT NULL, `pre_harvest_days` INTEGER NOT NULL, `chemical_safety` TEXT NOT NULL, `cultural_prevention` TEXT NOT NULL, `reference_res_key` TEXT, `photo_uri` TEXT, `is_from_cloud_ai` INTEGER NOT NULL, `created_at_millis` INTEGER NOT NULL, `location_id` TEXT, `department_name` TEXT NOT NULL DEFAULT '', `province_name` TEXT NOT NULL DEFAULT '', `municipality_name_override` TEXT NOT NULL DEFAULT '', `community_name` TEXT NOT NULL DEFAULT '', `latitude` REAL, `longitude` REAL)")
            v8.execSQL("CREATE INDEX IF NOT EXISTS `index_diagnoses_crop_id` ON `diagnoses` (`crop_id`)")
            v8.execSQL("CREATE INDEX IF NOT EXISTS `index_diagnoses_pest_id` ON `diagnoses` (`pest_id`)")
            v8.execSQL("CREATE TABLE IF NOT EXISTS `expense_records` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `diagnosis_id` INTEGER, `parcela_name` TEXT NOT NULL, `crop_name` TEXT NOT NULL, `treatment_name` TEXT NOT NULL, `input_name` TEXT NOT NULL, `input_cost_bs` REAL NOT NULL, `labor_days` REAL NOT NULL, `labor_daily_rate_bs` REAL NOT NULL, `total_cost_bs` REAL NOT NULL, `notes` TEXT NOT NULL, `recorded_at_millis` INTEGER NOT NULL)")
            v8.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_records_diagnosis_id` ON `expense_records` (`diagnosis_id`)")
            v8.execSQL("CREATE TABLE IF NOT EXISTS `weather_alerts` (`id` TEXT NOT NULL, `municipality` TEXT NOT NULL, `title` TEXT NOT NULL, `hazard_type` TEXT NOT NULL, `risk_level` TEXT NOT NULL, `window_label` TEXT NOT NULL, `min_temp_c` INTEGER NOT NULL, `wind_kmh` INTEGER NOT NULL, `rain_probability_pct` INTEGER NOT NULL, `detail` TEXT NOT NULL, `crop_recommendation` TEXT NOT NULL, `cached_at_millis` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            v8.execSQL("CREATE INDEX IF NOT EXISTS `index_weather_alerts_municipality` ON `weather_alerts` (`municipality`)")
            v8.execSQL("CREATE TABLE IF NOT EXISTS `saved_diagnoses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `diagnosisCode` TEXT NOT NULL, `parcelaName` TEXT NOT NULL, `municipalityName` TEXT NOT NULL, `cropDisplayName` TEXT NOT NULL, `commonName` TEXT NOT NULL, `localName` TEXT NOT NULL, `scientificName` TEXT NOT NULL, `categoryName` TEXT NOT NULL, `urgencyName` TEXT NOT NULL, `harvestImpactAlert` TEXT NOT NULL, `symptomsJoined` TEXT NOT NULL, `organicName` TEXT NOT NULL, `organicIngredientsJoined` TEXT NOT NULL, `organicStepsJoined` TEXT NOT NULL, `organicApplication` TEXT NOT NULL, `chemicalActive` TEXT NOT NULL, `chemicalDosage` TEXT NOT NULL, `chemicalFrequency` TEXT NOT NULL, `chemicalCarenciaDays` INTEGER NOT NULL, `chemicalSafety` TEXT NOT NULL, `culturalJoined` TEXT NOT NULL, `crossClimateAlert` TEXT NOT NULL, `photoUri` TEXT, `referenceResKey` TEXT, `isFromCloudAi` INTEGER NOT NULL, `timestampMillis` INTEGER NOT NULL, `location_id` TEXT, `department_name` TEXT NOT NULL DEFAULT '', `province_name` TEXT NOT NULL DEFAULT '', `community_name` TEXT NOT NULL DEFAULT '')")
            v8.execSQL("CREATE TABLE IF NOT EXISTS `cost_entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `parcelaName` TEXT NOT NULL, `cropName` TEXT NOT NULL, `diagnosisTitle` TEXT NOT NULL, `inputName` TEXT NOT NULL, `inputCostBs` REAL NOT NULL, `laborDays` REAL NOT NULL, `laborDailyRateBs` REAL NOT NULL, `totalCostBs` REAL NOT NULL, `notes` TEXT NOT NULL, `timestampMillis` INTEGER NOT NULL)")
            v8.execSQL("CREATE TABLE IF NOT EXISTS `weather_reports` (`province_id` TEXT NOT NULL, `department_id` TEXT NOT NULL, `department_name` TEXT NOT NULL, `province_name` TEXT NOT NULL, `piso_ecologico` TEXT NOT NULL, `latitude` REAL NOT NULL, `longitude` REAL NOT NULL, `current_temp_c` REAL NOT NULL, `min_temp_c` REAL NOT NULL, `max_temp_c` REAL NOT NULL, `humidity_pct` INTEGER NOT NULL, `precipitation_mm` REAL NOT NULL, `wind_speed_kmh` REAL NOT NULL, `overall_risk` TEXT NOT NULL, `summary_headline` TEXT NOT NULL, `alerts` TEXT NOT NULL, `crop_recommendations` TEXT NOT NULL, `weekly_trend_raw` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `is_offline_fallback` INTEGER NOT NULL, PRIMARY KEY(`province_id`))")
            v8.execSQL("CREATE INDEX IF NOT EXISTS `index_weather_reports_department_id` ON `weather_reports` (`department_id`)")
            v8.execSQL("CREATE INDEX IF NOT EXISTS `index_weather_reports_timestamp` ON `weather_reports` (`timestamp`)")
            v8.execSQL("CREATE TABLE IF NOT EXISTS `soil_reports` (`province_id` TEXT NOT NULL, `department_id` TEXT NOT NULL, `department_name` TEXT NOT NULL, `province_name` TEXT NOT NULL, `piso_ecologico` TEXT NOT NULL, `latitude` REAL NOT NULL, `longitude` REAL NOT NULL, `observation_date` TEXT NOT NULL, `surface_moisture_pct` INTEGER NOT NULL, `root_zone_moisture_pct` INTEGER NOT NULL, `soil_temp_c` REAL NOT NULL, `solar_radiation_kwh` REAL NOT NULL, `risk_level` TEXT NOT NULL, `soil_status_title` TEXT NOT NULL, `soil_diagnosis_summary` TEXT NOT NULL, `conservation_plan_steps` TEXT NOT NULL, `weekly_soil_trend_raw` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `is_offline_fallback` INTEGER NOT NULL, PRIMARY KEY(`province_id`))")
            v8.execSQL("CREATE INDEX IF NOT EXISTS `index_soil_reports_department_id` ON `soil_reports` (`department_id`)")
            v8.execSQL("CREATE INDEX IF NOT EXISTS `index_soil_reports_timestamp` ON `soil_reports` (`timestamp`)")
            v8.execSQL("CREATE TABLE IF NOT EXISTS `agricultural_locations` (`id` TEXT NOT NULL, `department_id` TEXT NOT NULL, `department_name` TEXT NOT NULL, `province_id` TEXT NOT NULL, `province_name` TEXT NOT NULL, `municipality_id` TEXT NOT NULL, `municipality_name` TEXT NOT NULL, `community_id` TEXT, `community_name` TEXT NOT NULL, `parcela_name` TEXT NOT NULL, `latitude` REAL NOT NULL, `longitude` REAL NOT NULL, `altitude_meters` INTEGER, `coordinate_source` TEXT NOT NULL, `ecological_region` TEXT, `is_favorite` INTEGER NOT NULL, `is_active` INTEGER NOT NULL, `updated_at_millis` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            v8.execSQL("CREATE INDEX IF NOT EXISTS `index_agricultural_locations_municipality_id` ON `agricultural_locations` (`municipality_id`)")
            v8.execSQL("CREATE INDEX IF NOT EXISTS `index_agricultural_locations_is_active` ON `agricultural_locations` (`is_active`)")
            v8.execSQL("CREATE INDEX IF NOT EXISTS `index_agricultural_locations_is_favorite` ON `agricultural_locations` (`is_favorite`)")
            v8.execSQL("CREATE TABLE IF NOT EXISTS `custom_communities` (`id` TEXT NOT NULL, `municipality_id` TEXT NOT NULL, `province_id` TEXT NOT NULL, `department_id` TEXT NOT NULL, `name` TEXT NOT NULL, `latitude` REAL, `longitude` REAL, `altitude_meters` INTEGER, `coordinate_source` TEXT NOT NULL, `created_at_millis` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            v8.execSQL("CREATE INDEX IF NOT EXISTS `index_custom_communities_municipality_id` ON `custom_communities` (`municipality_id`)")
            v8.execSQL("CREATE TABLE IF NOT EXISTS `weather_forecast_cache` (`location_key` TEXT NOT NULL, `location_id` TEXT NOT NULL, `department_name` TEXT NOT NULL, `province_name` TEXT NOT NULL, `municipality_name` TEXT NOT NULL, `community_name` TEXT NOT NULL, `parcela_name` TEXT NOT NULL, `latitude` REAL NOT NULL, `longitude` REAL NOT NULL, `fetched_at_millis` INTEGER NOT NULL, `valid_until_millis` INTEGER NOT NULL, `source_name` TEXT NOT NULL, `timezone` TEXT NOT NULL, `current_temp_c` REAL NOT NULL, `apparent_temp_c` REAL NOT NULL, `humidity_pct` INTEGER NOT NULL, `precipitation_mm` REAL NOT NULL, `wind_speed_kmh` REAL NOT NULL, `wind_gusts_kmh` REAL NOT NULL, `forecast_json` TEXT NOT NULL, PRIMARY KEY(`location_key`))")
            v8.execSQL("CREATE INDEX IF NOT EXISTS `index_weather_forecast_cache_location_id` ON `weather_forecast_cache` (`location_id`)")
            v8.execSQL("CREATE INDEX IF NOT EXISTS `index_weather_forecast_cache_fetched_at_millis` ON `weather_forecast_cache` (`fetched_at_millis`)")
            v8.execSQL("INSERT INTO `weather_forecast_cache` VALUES ('loc_w_1','loc_1','La Paz','Aroma','Patacamaya','Chiarumani','Parcela 1',-17.23,-67.92,1000,2000,'Open-Meteo','America/La_Paz',10.0,9.0,45,0.0,12.0,18.0,'{}')")
            v8.version = 8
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
            assertNotNull(migratedDb.weatherCacheDao().getByLocationKey("loc_w_1"))
            assertNull(migratedDb.nasaPowerCacheDao().getByCellPeriodKey("-17.24|-67.92|30"))
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    @Test
    fun `soil conservation screen renders all states charts limitations and period switches`() {
        val dep = BoliviaLocations.findDepartamento("la_paz")
        val prov = BoliviaLocations.findProvincia("lp_aroma")
        val service = buildServiceWithInterceptor { 200 to sampleNasaPowerJson() }
        val series = runBlocking { service.fetchHistoricalSeries(patacamayaLocation, NasaPowerPeriod.DAYS_30) }
        val diagnosis = SoilConservationEngine().evaluate(series, patacamayaLocation)

        val uiState = MutableStateFlow<SoilUiState>(SoilUiState.Loading)
        var selectedPeriod = NasaPowerPeriod.DAYS_30
        var retryClicks = 0

        composeRule.setContent {
            JarkaYapuTheme(darkTheme = false) {
                val current by uiState.collectAsState()
                SoilConservationScreen(
                    soilUiState = current,
                    activeLocation = patacamayaLocation,
                    selectedDepartment = dep,
                    selectedProvince = prov,
                    selectedPeriod = selectedPeriod,
                    consultationContext = SoilConsultationContext(),
                    connectivityMode = ConnectivityMode.ONLINE_NUBE,
                    openMeteoCrossSummary = "Pronóstico 7d Open-Meteo: 2 °C mín en Patacamaya",
                    onSelectDepartment = {},
                    onSelectProvince = {},
                    onSelectPeriod = { selectedPeriod = it },
                    onSelectCrop = {},
                    onSelectStage = {},
                    onSelectSlope = {},
                    onObservationChange = {},
                    onRefreshSoil = { retryClicks++ },
                    onChangeLocation = {}
                )
            }
        }

        // 1. Loading
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("soil_screen_list").performScrollToNode(hasTestTag("open_meteo_vs_nasa_separation_banner"))
        composeRule.onNodeWithTag("open_meteo_vs_nasa_separation_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("soil_screen_list").performScrollToNode(hasTestTag("nasa_loading_card"))
        composeRule.onNodeWithTag("nasa_loading_card").assertIsDisplayed()

        // 2. Empty (offline sin caché)
        uiState.value = SoilUiState.Empty("Patacamaya", "30 días", "Sin series guardadas")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("soil_screen_list").performScrollToNode(hasTestTag("nasa_empty_card"))
        composeRule.onNodeWithTag("nasa_empty_card").assertIsDisplayed()

        // 3. Error + Reintentar
        uiState.value = SoilUiState.Error("HTTP 422", canRetry = true)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("soil_screen_list").performScrollToNode(hasTestTag("nasa_error_card"))
        composeRule.onNodeWithTag("nasa_retry_button").performClick()
        assertEquals(1, retryClicks)

        // 4. Cached vencido -> tarjetas, gráficas, diagnóstico y limitaciones científicas
        uiState.value = SoilUiState.Cached(
            series = series,
            diagnosis = diagnosis,
            cacheAgeMinutes = 900L,
            isStale = true,
            isRefreshing = false
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("soil_screen_list").performScrollToNode(hasTestTag("period_chip_90"))
        composeRule.onNodeWithTag("period_chip_90").performClick()
        assertEquals(NasaPowerPeriod.DAYS_90, selectedPeriod)

        composeRule.onNodeWithTag("soil_screen_list").performScrollToNode(hasTestTag("nasa_cached_banner"))
        composeRule.onNodeWithTag("nasa_stale_badge").assertIsDisplayed()

        composeRule.onNodeWithTag("soil_screen_list").performScrollToNode(hasTestTag("nasa_telemetry_card"))
        composeRule.onNodeWithTag("nasa_telemetry_card").assertIsDisplayed()

        composeRule.onNodeWithTag("soil_screen_list").performScrollToNode(hasTestTag("nasa_moisture_chart_card"))
        composeRule.onNodeWithTag("nasa_moisture_canvas").assertExists()

        composeRule.onNodeWithTag("soil_screen_list").performScrollToNode(hasTestTag("nasa_thermal_precip_chart_card"))
        composeRule.onNodeWithTag("nasa_thermal_precip_canvas").assertExists()

        composeRule.onNodeWithTag("soil_screen_list").performScrollToNode(hasTestTag("soil_scientific_limitations_card"))
        composeRule.onNodeWithTag("soil_scientific_limitations_card").assertIsDisplayed()
        composeRule.onNodeWithText("laboratorio agrícola", substring = true).assertExists()
    }
}
