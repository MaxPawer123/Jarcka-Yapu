package com.example

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.core.content.ContextCompat
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.data.BoliviaLocations
import com.example.data.local.JarkaYapuDatabase
import com.example.model.BoliviaTelemetryUiState
import com.example.model.ConnectivityMode
import com.example.model.Municipality
import com.example.model.SoilReport
import com.example.model.UrgencyLevel
import com.example.model.WeatherReport
import com.example.network.ClimaBoliviaService
import com.example.network.NasaSueloService
import com.example.notifications.ClimateAlertScheduler
import com.example.notifications.ClimateAlertWorker
import com.example.notifications.ClimateCriticalAlertEvaluator
import com.example.notifications.ClimateNotificationHelper
import com.example.notifications.CriticalConditionType
import com.example.ui.screens.BoliviaFocusSection
import com.example.ui.screens.ClimaYSueloBoliviaScreen
import com.example.ui.theme.JarkaYapuTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ClimateNotificationServiceRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `evaluator detects imminent frost and excess humidity accurately`() {
        val dep = BoliviaLocations.findDepartamento("la_paz")
        val prov = BoliviaLocations.findProvincia("lp_aroma")

        val frostWeather = WeatherReport(
            provinceId = prov.id,
            departmentId = dep.id,
            departmentName = dep.nombre,
            provinceName = prov.nombre,
            pisoEcologico = prov.pisoEcologico.displayName,
            latitude = prov.latitud,
            longitude = prov.longitud,
            currentTempC = 4.0,
            minTempC = -1.8,
            maxTempC = 13.0,
            humidityPct = 48,
            precipitationMm = 0.0,
            windSpeedKmh = 10.0,
            overallRisk = UrgencyLevel.ALTO,
            summaryHeadline = "Helada nocturna",
            alerts = listOf("Helada"),
            cropRecommendations = emptyList()
        )
        val frostAssessment = ClimateCriticalAlertEvaluator.evaluate(frostWeather)
        assertTrue(frostAssessment.isCritical)
        assertTrue(frostAssessment.types.contains(CriticalConditionType.FROST_IMMINENT))
        assertFalse(frostAssessment.types.contains(CriticalConditionType.EXCESS_HUMIDITY))

        val humidSoil = SoilReport(
            provinceId = prov.id,
            departmentId = dep.id,
            departmentName = dep.nombre,
            provinceName = prov.nombre,
            pisoEcologico = prov.pisoEcologico.displayName,
            latitude = prov.latitud,
            longitude = prov.longitud,
            observationDate = "15/03/2025",
            surfaceMoisturePct = 86,
            rootZoneMoisturePct = 84,
            soilTempC = 14.0,
            solarRadiationKwh = 3.8,
            riskLevel = UrgencyLevel.ALTO,
            soilStatusTitle = "Saturación",
            soilDiagnosisSummary = "Exceso de agua",
            conservationPlanSteps = emptyList()
        )
        val humidWeather = frostWeather.copy(
            minTempC = 11.0,
            currentTempC = 17.0,
            humidityPct = 89,
            precipitationMm = 12.5
        )
        val humidityAssessment = ClimateCriticalAlertEvaluator.evaluate(humidWeather, humidSoil)
        assertTrue(humidityAssessment.isCritical)
        assertTrue(humidityAssessment.types.contains(CriticalConditionType.EXCESS_HUMIDITY))

        val mildWeather = frostWeather.copy(
            minTempC = 9.0,
            currentTempC = 18.0,
            maxTempC = 23.0,
            humidityPct = 54,
            precipitationMm = 0.2,
            windSpeedKmh = 9.0
        )
        val mildAssessment = ClimateCriticalAlertEvaluator.evaluate(mildWeather, null)
        assertFalse(mildAssessment.isCritical)
    }

    @Test
    fun `background worker posts critical local notification and scheduler enqueues periodic monitoring`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        assertEquals(
            PackageManager.PERMISSION_GRANTED,
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS)
        )

        val prefs = context.getSharedPreferences("jarka_yapu_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val db = Room.inMemoryDatabaseBuilder(context, JarkaYapuDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            // Verificar programación periódica WorkManager para ejecución con app cerrada
            WorkManagerTestInitHelper.initializeTestWorkManager(context)
            ClimateAlertScheduler.schedulePeriodicMonitoring(context)
            val workInfos = WorkManager.getInstance(context)
                .getWorkInfosForUniqueWork(ClimateAlertScheduler.UNIQUE_PERIODIC_WORK_NAME)
                .get()
            assertTrue("Debe existir trabajo periódico registrado", workInfos.isNotEmpty())
            assertTrue(
                workInfos.any {
                    it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.RUNNING
                }
            )

            val criticalWeatherJson = """
                {
                  "current": {
                    "temperature_2m": 1.2,
                    "relative_humidity_2m": 88,
                    "precipitation": 9.5,
                    "wind_speed_10m": 14.0
                  },
                  "daily": {
                    "time": ["2025-03-14","2025-03-15"],
                    "temperature_2m_min": [2.0, -2.1],
                    "temperature_2m_max": [14.0, 12.5],
                    "relative_humidity_2m_mean": [75, 88],
                    "precipitation_sum": [3.0, 9.5]
                  }
                }
            """.trimIndent()

            val result = ClimateAlertWorker.executeMonitoringCheck(
                context = context,
                climaService = ClimaBoliviaService { criticalWeatherJson },
                ignoreCooldown = true
            )
            assertEquals(androidx.work.ListenableWorker.Result.success(), result)

            val nm = context.getSystemService(NotificationManager::class.java)
            assertNotNull(nm)
            val channel = nm.getNotificationChannel(ClimateNotificationHelper.CHANNEL_ID)
            assertNotNull("Debe crearse el canal de notificaciones", channel)
            assertEquals(NotificationManager.IMPORTANCE_HIGH, channel.importance)

            val posted = Shadows.shadowOf(nm).allNotifications
            assertTrue("Debe publicarse la notificación crítica local", posted.isNotEmpty())
            val notification = posted.last()
            val extras = notification.extras
            val title = extras.getString(android.app.Notification.EXTRA_TITLE).orEmpty()
            assertTrue("Título debe mencionar helada o humedad: $title", title.contains("Helada", ignoreCase = true))
            assertNotNull(notification.contentIntent)
        } finally {
            db.close()
        }
    }

    @Test
    fun `clima screen renders background notification controls card`() {
        val dep = BoliviaLocations.findDepartamento("la_paz")
        val prov = BoliviaLocations.findProvincia("lp_aroma")
        val weather = ClimaBoliviaService().buildOfflineFallbackReport(dep, prov)
        val soil = NasaSueloService().buildOfflineFallbackReport(dep, prov)

        composeRule.setContent {
            JarkaYapuTheme(darkTheme = false) {
                ClimaYSueloBoliviaScreen(
                    focusSection = BoliviaFocusSection.CLIMA,
                    connectivityMode = ConnectivityMode.ONLINE_NUBE,
                    selectedDepartment = dep,
                    selectedProvince = prov,
                    weatherState = BoliviaTelemetryUiState.Success(
                        data = weather,
                        sourceBadge = "En vivo · Open-Meteo"
                    ),
                    soilState = BoliviaTelemetryUiState.Success(
                        data = soil,
                        sourceBadge = "En vivo · NASA POWER"
                    ),
                    selectedAromaMunicipality = Municipality.SICA_SICA,
                    climateAlertsEnabled = true,
                    hasNotificationPermission = true,
                    lastAlertStatus = "Último chequeo: monitoreo activo",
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
            .performScrollToNode(hasTestTag("climate_alerts_control_card"))
        composeRule.onNodeWithTag("climate_alerts_control_card").assertIsDisplayed()
        composeRule.onNodeWithTag("climate_alerts_switch").assertIsDisplayed()
        composeRule.onNodeWithTag("test_climate_notification_button").assertIsDisplayed()
    }

    @Test
    fun `active location worker posts critical notification using OpenMeteoService`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val prefs = context.getSharedPreferences("jarka_yapu_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val activeLoc = com.example.data.repository.LocationRepository.getInstance(context).ensureInitialized()
        val fakeApi = object : com.example.network.OpenMeteoApi {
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
                return retrofit2.Response.success(
                    com.example.network.WeatherResponseDto(
                        latitude = latitude,
                        longitude = longitude,
                        timezone = timezone,
                        current = com.example.network.CurrentWeatherDto(
                            time = "2026-03-15T06:00",
                            temperature2m = 0.8,
                            relativeHumidity2m = 68,
                            apparentTemperature = -1.0,
                            precipitation = 0.0,
                            rain = 0.0,
                            weatherCode = 0,
                            windSpeed10m = 10.0,
                            windDirection10m = 180,
                            windGusts10m = 15.0
                        ),
                        daily = com.example.network.DailyWeatherDto(
                            time = listOf("2026-03-15"),
                            temperature2mMax = listOf(12.5),
                            temperature2mMin = listOf(-2.5),
                            precipitationSum = listOf(0.0),
                            precipitationProbabilityMax = listOf(5),
                            windSpeed10mMax = listOf(12.0),
                            windGusts10mMax = listOf(18.0),
                            et0FaoEvapotranspiration = listOf(3.1),
                            sunrise = listOf("2026-03-15T06:30"),
                            sunset = listOf("2026-03-15T18:35"),
                            weatherCode = listOf(0)
                        )
                    )
                )
            }
        }

        val result = ClimateAlertWorker.executeActiveLocationMonitoringCheck(
            context = context,
            openMeteoService = com.example.network.OpenMeteoService(api = fakeApi),
            ignoreCooldown = true
        )
        assertEquals(androidx.work.ListenableWorker.Result.success(), result)

        val nm = context.getSystemService(NotificationManager::class.java)
        val posted = Shadows.shadowOf(nm).allNotifications
        assertTrue("Debe publicarse notificación crítica para ubicación activa", posted.isNotEmpty())
        val title = posted.last().extras.getString(android.app.Notification.EXTRA_TITLE).orEmpty()
        assertTrue("Título debe mencionar municipio activo (${activeLoc.municipalityName}): $title", title.contains(activeLoc.municipalityName))
    }
}
