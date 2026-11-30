package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.BoliviaLocations
import com.example.data.local.JarkaYapuDatabase
import com.example.data.repository.JarkaYapuRepository
import com.example.model.BoliviaTelemetryUiState
import com.example.model.ConnectivityMode
import com.example.model.Municipality
import com.example.model.SoilReport
import com.example.model.UrgencyLevel
import com.example.model.WeatherReport
import com.example.network.ClimaBoliviaService
import com.example.network.NasaSueloService
import com.example.ui.screens.BoliviaFocusSection
import com.example.ui.screens.ClimaYSueloBoliviaScreen
import com.example.ui.theme.JarkaYapuTheme
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TelemetryCacheRepositoryRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `repository emits cached Room data immediately then updates with fresh API data`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, JarkaYapuDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        try {
            val dep = BoliviaLocations.findDepartamento("la_paz")
            val prov = BoliviaLocations.findProvincia("lp_aroma")

            val cachedWeather = WeatherReport(
                provinceId = prov.id,
                departmentId = dep.id,
                departmentName = dep.nombre,
                provinceName = prov.nombre,
                pisoEcologico = prov.pisoEcologico.displayName,
                latitude = prov.latitud,
                longitude = prov.longitud,
                currentTempC = 7.0,
                minTempC = -1.0,
                maxTempC = 14.0,
                humidityPct = 50,
                precipitationMm = 0.0,
                windSpeedKmh = 12.0,
                overallRisk = UrgencyLevel.ALTO,
                summaryHeadline = "Caché local previo",
                alerts = listOf("Alerta previa en caché"),
                cropRecommendations = listOf("Recomendación en caché")
            )
            val cachedSoil = SoilReport(
                provinceId = prov.id,
                departmentId = dep.id,
                departmentName = dep.nombre,
                provinceName = prov.nombre,
                pisoEcologico = prov.pisoEcologico.displayName,
                latitude = prov.latitud,
                longitude = prov.longitud,
                observationDate = "10/03/2025",
                surfaceMoisturePct = 28,
                rootZoneMoisturePct = 35,
                soilTempC = 11.0,
                solarRadiationKwh = 5.4,
                riskLevel = UrgencyLevel.MEDIO,
                soilStatusTitle = "Suelo en caché",
                soilDiagnosisSummary = "Resumen en caché",
                conservationPlanSteps = listOf("Paso en caché")
            )

            db.weatherReportDao().upsert(cachedWeather)
            db.soilReportDao().upsert(cachedSoil)

            val freshWeatherJson = """
                {
                  "current": {
                    "temperature_2m": 13.5,
                    "relative_humidity_2m": 44,
                    "precipitation": 0.0,
                    "wind_speed_10m": 10.0
                  },
                  "daily": {
                    "time": ["2025-03-09","2025-03-10","2025-03-11","2025-03-12","2025-03-13","2025-03-14","2025-03-15"],
                    "temperature_2m_min": [-1.2, 0.1, 1.0, -0.5, 1.4, 2.0, 2.5],
                    "temperature_2m_max": [14.0, 15.1, 15.8, 13.9, 16.0, 16.4, 17.0],
                    "relative_humidity_2m_mean": [58, 54, 51, 62, 49, 46, 44],
                    "precipitation_sum": [0.4, 0.0, 0.0, 1.2, 0.0, 0.0, 0.0]
                  }
                }
            """.trimIndent()

            val freshSoilJson = """
                {
                  "parameters": {
                    "ALLSKY_SFC_SW_DWN": { "units": "kWh/m^2/day" }
                  },
                  "properties": {
                    "parameter": {
                      "GWETTOP": { "20250309": 0.30, "20250310": 0.33, "20250311": 0.36, "20250312": 0.38, "20250313": 0.41, "20250314": 0.43, "20250315": 0.45 },
                      "GWETROOT": { "20250309": 0.40, "20250310": 0.42, "20250311": 0.44, "20250312": 0.47, "20250313": 0.49, "20250314": 0.50, "20250315": 0.52 },
                      "TS": { "20250309": 12.1, "20250310": 12.8, "20250311": 13.5, "20250312": 13.9, "20250313": 14.4, "20250314": 14.8, "20250315": 15.2 },
                      "ALLSKY_SFC_SW_DWN": { "20250315": 5.8 }
                    }
                  }
                }
            """.trimIndent()

            val repo = JarkaYapuRepository(
                context = context,
                savedDiagnosisDao = db.savedDiagnosisDao(),
                costEntryDao = db.costEntryDao(),
                weatherReportDao = db.weatherReportDao(),
                soilReportDao = db.soilReportDao(),
                climaBoliviaService = ClimaBoliviaService { freshWeatherJson },
                nasaSueloService = NasaSueloService { freshSoilJson }
            )

            val weatherEmissions = repo.streamWeatherReport(dep, prov, shouldFetchRemote = true).toList()
            assertEquals(2, weatherEmissions.size)
            val firstWeather = weatherEmissions[0] as BoliviaTelemetryUiState.Success
            assertEquals(7.0, firstWeather.data.currentTempC, 0.01)
            assertTrue(firstWeather.isRefreshing)

            val secondWeather = weatherEmissions[1] as BoliviaTelemetryUiState.Success
            assertEquals(13.5, secondWeather.data.currentTempC, 0.01)
            assertEquals(7, secondWeather.data.trendPoints().size)
            assertFalse(secondWeather.isRefreshing)
            assertEquals(13.5, db.weatherReportDao().getByProvince(prov.id)?.currentTempC ?: 0.0, 0.01)

            val soilEmissions = repo.streamSoilReport(dep, prov, shouldFetchRemote = true).toList()
            assertEquals(2, soilEmissions.size)
            val firstSoil = soilEmissions[0] as BoliviaTelemetryUiState.Success
            assertEquals(28, firstSoil.data.surfaceMoisturePct)
            assertTrue(firstSoil.isRefreshing)

            val secondSoil = soilEmissions[1] as BoliviaTelemetryUiState.Success
            assertEquals(45, secondSoil.data.surfaceMoisturePct)
            assertEquals(7, secondSoil.data.soilTrendPoints().size)
            assertFalse(secondSoil.isRefreshing)
            assertEquals(45, db.soilReportDao().getByProvince(prov.id)?.surfaceMoisturePct)

            // Fallo de red conserva el último dato guardado con advertencia sin reemplazar con Error
            val failingRepo = JarkaYapuRepository(
                context = context,
                savedDiagnosisDao = db.savedDiagnosisDao(),
                costEntryDao = db.costEntryDao(),
                weatherReportDao = db.weatherReportDao(),
                soilReportDao = db.soilReportDao(),
                climaBoliviaService = ClimaBoliviaService { throw IOException("Timeout simulado") },
                nasaSueloService = NasaSueloService { throw IOException("Timeout simulado") }
            )
            val fallbackEmissions = failingRepo.streamWeatherReport(dep, prov, shouldFetchRemote = true).toList()
            assertEquals(2, fallbackEmissions.size)
            val recovered = fallbackEmissions[1] as BoliviaTelemetryUiState.Success
            assertEquals(13.5, recovered.data.currentTempC, 0.01)
            assertFalse(recovered.isRefreshing)
            assertNotNull(recovered.networkWarning)
        } finally {
            db.close()
        }
    }

    @Test
    fun `clima y suelo screen displays cached data and background refresh indicator simultaneously`() {
        val dep = BoliviaLocations.findDepartamento("la_paz")
        val prov = BoliviaLocations.findProvincia("lp_aroma")
        val cachedWeather = ClimaBoliviaService().buildOfflineFallbackReport(dep, prov)
        val cachedSoil = NasaSueloService().buildOfflineFallbackReport(dep, prov)

        composeRule.setContent {
            JarkaYapuTheme(darkTheme = false) {
                ClimaYSueloBoliviaScreen(
                    focusSection = BoliviaFocusSection.CLIMA,
                    connectivityMode = ConnectivityMode.ONLINE_NUBE,
                    selectedDepartment = dep,
                    selectedProvince = prov,
                    weatherState = BoliviaTelemetryUiState.Success(
                        data = cachedWeather,
                        sourceBadge = "Room Caché · Guardado",
                        isRefreshing = true
                    ),
                    soilState = BoliviaTelemetryUiState.Success(
                        data = cachedSoil,
                        sourceBadge = "Room Caché · Guardado",
                        isRefreshing = true
                    ),
                    selectedAromaMunicipality = Municipality.SICA_SICA,
                    onSelectDepartment = {},
                    onSelectProvince = {},
                    onSelectAromaMunicipality = {},
                    onRefreshTelemetry = {},
                    onUseOfflineFallback = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("bolivia_weather_card"))
        composeRule.onNodeWithTag("bolivia_weather_card").assertIsDisplayed()
        composeRule.onNodeWithTag("weather_background_refresh_indicator").assertIsDisplayed()
        composeRule.onNodeWithTag("weather_trend_chart_card").performScrollTo()
        composeRule.onNodeWithTag("weather_trend_chart_card").assertIsDisplayed()
        composeRule.onNodeWithTag("temperature_trend_canvas").assertExists()
        composeRule.onNodeWithTag("humidity_trend_canvas").assertExists()
        composeRule.onNodeWithTag("weather_day_chip_0").performClick()
        composeRule.onNodeWithText("Día D-6").assertIsDisplayed()

        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("bolivia_soil_card"))
        composeRule.onNodeWithTag("bolivia_soil_card").assertIsDisplayed()
        composeRule.onNodeWithTag("soil_background_refresh_indicator").assertIsDisplayed()
        composeRule.onNodeWithTag("soil_trend_chart_card").performScrollTo()
        composeRule.onNodeWithTag("soil_trend_chart_card").assertIsDisplayed()
        composeRule.onNodeWithTag("soil_trend_canvas").assertExists()
        composeRule.onNodeWithTag("soil_day_chip_0").performClick()
        composeRule.onNodeWithText("Obs. D-6").assertIsDisplayed()
    }
}
