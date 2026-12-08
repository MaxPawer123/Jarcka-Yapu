package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.printToString
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.auth.AuthRepository
import com.example.auth.AuthUserProfile
import com.example.data.BoliviaLocations
import com.example.data.LocalAgronomyDataset
import com.example.data.PisoEcologico
import com.example.data.local.JarkaYapuDatabase
import com.example.data.local.NasaPowerCacheEntity
import com.example.data.local.WeatherCacheEntity
import com.example.data.preferences.AppPreferencesRepository
import com.example.data.repository.LocationRepository
import com.example.model.AgriculturalWeatherForecast
import com.example.model.CostEntryEntity
import com.example.model.Diagnosis
import com.example.model.Municipality
import com.example.model.NasaPowerAgroSeries
import com.example.model.NasaPowerPeriod
import com.example.model.ProblemCategory
import com.example.model.SavedDiagnosisEntity
import com.example.model.SoilReport
import com.example.model.UrgencyLevel
import com.example.model.WeatherReport
import com.example.network.ClimaBoliviaService
import com.example.network.CurrentWeatherDto
import com.example.network.DailyWeatherDto
import com.example.network.HourlyWeatherDto
import com.example.network.NasaPowerHeaderDto
import com.example.network.NasaPowerParameterMetaDto
import com.example.network.NasaPowerPropertiesDto
import com.example.network.NasaPowerResponseDto
import com.example.network.NasaPowerService
import com.example.network.NasaSueloService
import com.example.network.OpenMeteoService
import com.example.network.WeatherResponseDto
import com.example.pdf.DiagnosisPdfReportGenerator
import com.example.ui.screens.toDiagnosisModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import androidx.core.content.FileProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppStartupRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun clearFileProviderCacheBeforeTest() {
        clearFileProviderStaticCache()
        AuthRepository.setAuthenticatedTestUserForTest(
            AuthUserProfile(
                uid = "test_user_startup",
                displayName = "Agricultor Aroma",
                email = "agricultor@jarkayapu.bo"
            )
        )
        AppPreferencesRepository.setOnboardingCompletedOverrideForTest(true)
    }

    @After
    fun resetTestHooksAfterTest() {
        DiagnosisPdfReportGenerator.resetDefaultBackendForTest()
        AuthRepository.setAuthenticatedTestUserForTest(null)
        AppPreferencesRepository.setOnboardingCompletedOverrideForTest(null)
        clearFileProviderStaticCache()
    }

    private fun clearFileProviderStaticCache() {
        runCatching {
            val field = FileProvider::class.java.getDeclaredField("sCache")
            field.isAccessible = true
            (field.get(null) as? MutableMap<*, *>)?.clear()
        }
    }

    private fun waitAndScrollToTag(listTag: String, targetTag: String, timeoutMillis: Long = 5_000) {
        val deadline = System.currentTimeMillis() + timeoutMillis
        var lastError: Throwable? = null
        while (System.currentTimeMillis() < deadline) {
            composeRule.waitForIdle()
            val found = runCatching {
                composeRule.onNodeWithTag(listTag).performScrollToNode(hasTestTag(targetTag))
                true
            }.onFailure { lastError = it }.getOrDefault(false)
            if (found) {
                composeRule.waitForIdle()
                return
            }
            Thread.sleep(40)
        }
        val tree = runCatching {
            composeRule.onNodeWithTag(listTag).printToString(maxDepth = Int.MAX_VALUE)
        }.getOrElse { it.toString() }
        throw AssertionError(
            "Timeout waiting for tag '$targetTag' inside '$listTag'. Tree:\n$tree",
            lastError
        )
    }

    @Test
    fun `app launches and navigates all modules without crashing`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("connectivity_mode_switch").assertExists()

        // Switch to AI scanner tab
        composeRule.onNodeWithTag("tab_ai_online").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("enable_online_mode_button").assertExists()

        // Switch back to offline tab and open first diagnosis
        composeRule.onNodeWithTag("tab_local_offline").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("diagnosis_card_quinua_kcona_kcona"))
        composeRule.onNodeWithTag("diagnosis_card_quinua_kcona_kcona").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("back_from_diagnosis_button").assertExists()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("generate_pdf_report_button"))
        composeRule.onNodeWithTag("generate_pdf_report_button").assertExists()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("back_from_diagnosis_button"))
        composeRule.onNodeWithTag("back_from_diagnosis_button").performClick()
        composeRule.waitForIdle()

        // Navigate across Clima, Suelos, Cuaderno (verificando selector nacional en Bloque 2)
        composeRule.onNodeWithTag("nav_clima").performClick()
        composeRule.waitForIdle()
        waitAndScrollToTag("climate_screen_list", "department_selector")
        composeRule.onNodeWithTag("department_selector").assertExists()
        waitAndScrollToTag("climate_screen_list", "province_selector")
        composeRule.onNodeWithTag("province_selector").assertExists()

        // Cambiar a Cochabamba en Bloque 2 y comprobar cascada de provincia
        waitAndScrollToTag("climate_screen_list", "department_selector")
        composeRule.onNodeWithTag("department_selector").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dept_option_cochabamba").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nav_suelos").performClick()
        composeRule.waitForIdle()
        waitAndScrollToTag("soil_screen_list", "department_selector")
        composeRule.onNodeWithTag("department_selector").assertExists()
        waitAndScrollToTag("soil_screen_list", "province_selector")
        composeRule.onNodeWithTag("province_selector").assertExists()

        composeRule.onNodeWithTag("nav_cuaderno").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `drawables and bundled fonts are valid`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val drawables = listOf(
            R.drawable.img_altiplano_hero,
            R.drawable.img_quinua_ref,
            R.drawable.img_papa_ref,
            R.drawable.img_zanahoria_ref,
            R.drawable.jarka_launcher_icon_fg
        )
        drawables.forEach { resId ->
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(context.resources, resId, opts)
            assertTrue("Drawable $resId failed to decode", opts.outWidth > 0 && opts.outHeight > 0)
        }

        val fonts = listOf(R.font.outfit, R.font.plus_jakarta_sans)
        fonts.forEach { fontRes ->
            context.resources.openRawResource(fontRes).use { stream ->
                val bytes = stream.readBytes()
                assertTrue("Font $fontRes is too small", bytes.size > 10_000)
            }
        }
    }

    @Test
    fun `room migrates cleanly from legacy v1 or v2 database without crashing`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_legacy_upgrade.db"
        val dbFile: File = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        // Create a legacy v2 SQLite database with an older schema and a pre-existing user record
        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { legacy ->
            legacy.execSQL("CREATE TABLE IF NOT EXISTS saved_diagnoses (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, commonName TEXT NOT NULL)")
            legacy.execSQL("INSERT INTO saved_diagnoses (id, commonName) VALUES (101, 'Polilla heredada v2')")
            legacy.version = 2
        }

        val db = Room.databaseBuilder(context, JarkaYapuDatabase::class.java, dbName)
            .addMigrations(*JarkaYapuDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        try {
            val migratedRecords = db.savedDiagnosisDao().observeAll().first()
            assertTrue(
                "La migración explícita debe conservar los registros anteriores de Room",
                migratedRecords.any { it.id == 101L && it.commonName == "Polilla heredada v2" }
            )

            val savedId = db.savedDiagnosisDao().insert(
                SavedDiagnosisEntity(
                    diagnosisCode = "test",
                    parcelaName = "Parcela Test",
                    municipalityName = "Sica Sica",
                    cropDisplayName = "Quinua",
                    commonName = "Polilla",
                    localName = "Kcona kcona",
                    scientificName = "Eurysacca",
                    categoryName = "INSECTO_PLAGA",
                    urgencyName = "ALTO",
                    harvestImpactAlert = "Alto",
                    symptomsJoined = "S1",
                    organicName = "Bt",
                    organicIngredientsJoined = "Agua",
                    organicStepsJoined = "Mezclar",
                    organicApplication = "Tarde",
                    chemicalActive = "Spinosad",
                    chemicalDosage = "15 ml",
                    chemicalFrequency = "12 días",
                    chemicalCarenciaDays = 15,
                    chemicalSafety = "Guantes",
                    culturalJoined = "Rotación",
                    crossClimateAlert = "Sin helada",
                    photoUri = null,
                    referenceResKey = "img_quinua_ref",
                    isFromCloudAi = false
                )
            )
            assertTrue(savedId > 0)
            assertEquals(2, db.savedDiagnosisDao().observeAll().first().size)

            val costId = db.costEntryDao().insert(
                CostEntryEntity(
                    parcelaName = "Parcela Test",
                    cropName = "Quinua",
                    diagnosisTitle = "Polilla",
                    inputName = "Bt",
                    inputCostBs = 20.0,
                    laborDays = 1.0,
                    laborDailyRateBs = 100.0,
                    totalCostBs = 120.0,
                    notes = ""
                )
            )
            assertTrue(costId > 0)
            assertTrue(db.costEntryDao().observeAll().first().isNotEmpty())

            val weatherEntity = WeatherReport(
                provinceId = "lp_aroma",
                departmentId = "la_paz",
                departmentName = "La Paz",
                provinceName = "Aroma",
                pisoEcologico = "Altiplano",
                latitude = -17.258,
                longitude = -67.921,
                currentTempC = 8.5,
                minTempC = -1.2,
                maxTempC = 14.0,
                humidityPct = 48,
                precipitationMm = 0.0,
                windSpeedKmh = 24.0,
                overallRisk = UrgencyLevel.ALTO,
                summaryHeadline = "Helada nocturna en Aroma",
                alerts = listOf("Helada nocturna (-1.2 °C)"),
                cropRecommendations = listOf("Proteger quinua y papa"),
                timestamp = 1764380000000L
            )
            db.weatherReportDao().upsert(weatherEntity)
            val loadedWeather = db.weatherReportDao().getByProvince("lp_aroma")
            assertNotNull(loadedWeather)
            assertEquals("Aroma", loadedWeather?.provinceName)
            assertEquals(-17.258, loadedWeather?.latitude ?: 0.0, 0.001)
            assertEquals(-67.921, loadedWeather?.longitude ?: 0.0, 0.001)
            assertEquals(1764380000000L, loadedWeather?.timestamp)
            assertEquals(UrgencyLevel.ALTO, loadedWeather?.overallRisk)

            val soilEntity = SoilReport(
                provinceId = "lp_aroma",
                departmentId = "la_paz",
                departmentName = "La Paz",
                provinceName = "Aroma",
                pisoEcologico = "Altiplano",
                latitude = -17.258,
                longitude = -67.921,
                observationDate = "2025-03-14",
                surfaceMoisturePct = 28,
                rootZoneMoisturePct = 36,
                soilTempC = 13.4,
                solarRadiationKwh = 6.1,
                riskLevel = UrgencyLevel.MEDIO,
                soilStatusTitle = "Humedad moderada-baja",
                soilDiagnosisSummary = "Resumen de suelo",
                conservationPlanSteps = listOf("Incorporar biol y abono orgánico"),
                timestamp = 1764380000000L
            )
            db.soilReportDao().upsert(soilEntity)
            val loadedSoil = db.soilReportDao().observeByProvince("lp_aroma").first()
            assertNotNull(loadedSoil)
            assertEquals(-17.258, loadedSoil?.latitude ?: 0.0, 0.001)
            assertEquals(-67.921, loadedSoil?.longitude ?: 0.0, 0.001)
            assertEquals(1764380000000L, loadedSoil?.timestamp)
            assertEquals(28, loadedSoil?.surfaceMoisturePct)
            assertEquals(36, loadedSoil?.rootZoneMoisturePct)
        } finally {
            db.close()
            dbFile.delete()
        }
    }

    @Test
    fun `pdf generator creates valid PDF files for local and AI crop diagnoses`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val renderedPages = mutableListOf<Int>()

        fun createTestBackend(): DiagnosisPdfReportGenerator.PdfPageBackend {
            return object : DiagnosisPdfReportGenerator.PdfPageBackend {
                private val pageBitmaps = mutableListOf<Bitmap>()

                override fun beginPage(width: Int, height: Int, pageNumber: Int): Canvas {
                    renderedPages.add(pageNumber)
                    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    pageBitmaps.add(bmp)
                    return Canvas(bmp)
                }

                override fun endPage() = Unit

                override fun writeTo(output: java.io.OutputStream) {
                    val minimalPdf = "%PDF-1.4\n%JarkaYapuTestPages:${pageBitmaps.size}\n%%EOF\n".toByteArray()
                    output.write(minimalPdf)
                }

                override fun close() {
                    pageBitmaps.forEach { runCatching { it.recycle() } }
                    pageBitmaps.clear()
                }
            }
        }

        // 1. Cultivo local (Quinua)
        val localQuinua = LocalAgronomyDataset.localPestsAndDiseases.first()
            .toDiagnosisModel(
                municipality = Municipality.SICA_SICA,
                parcelaName = "Parcela Norte",
                climateCrossAlert = "Helada nocturna -2 C"
            )
        val localReady = DiagnosisPdfReportGenerator.generateDiagnosisPdfReport(
            context = context,
            diagnosis = localQuinua,
            creatorCredit = "Asociación Aroma",
            customLogoPath = null,
            backendFactory = { createTestBackend() }
        )
        val localFile = File(localReady.filePath)
        assertTrue("PDF local debe existir", localFile.exists() && localFile.length() > 20L)
        val localHeader = localFile.inputStream().use { it.readNBytes(5).decodeToString() }
        assertTrue("Archivo local debe tener cabecera %PDF-", localHeader == "%PDF-")
        assertTrue(localReady.shareUriString.contains("fileprovider"))
        assertTrue("Debe renderizar al menos 1 página para Quinua", renderedPages.isNotEmpty())

        // 2. Cultivo universal / IA (Haba con texto extenso multipágina)
        renderedPages.clear()
        val habaDiagnosis = Diagnosis(
            parcelaName = "Parcela Patacamaya Sur",
            municipality = Municipality.PATACAMAYA,
            cropId = "otro",
            cropName = "Haba",
            pestId = "ai_haba_01",
            commonName = "Mancha chocolate del haba",
            localName = "Ch'oqo / Mancha café",
            scientificName = "Botrytis fabae",
            category = ProblemCategory.HONGO_ENFERMEDAD,
            urgency = UrgencyLevel.ALTO,
            observedSymptoms = listOf(
                "Puntos necróticos marrón rojizo en hojas jóvenes.",
                "Lesiones que coalescen con humedad alta provocando secado foliar.",
                "Caída prematura de flores y vainas tiernas."
            ),
            recommendedOrganic = "Caldo Sulfocálcico + Trichoderma harzianum",
            recommendedChemical = "Azoxistrobina + Difenoconazol",
            crossClimateAlert = "Humedad nocturna superior al 75% en Patacamaya acelera esporulación.",
            harvestImpactAlert = "Puede reducir hasta 45% de vainas cuajadas si no se controla hoy.",
            organicIngredients = listOf(
                "250 ml de Caldo Sulfocálcico",
                "80 ml de jabón potásico adherente",
                "20 litros de agua sin cloro"
            ),
            organicSteps = listOf(
                "Llenar la mochila hasta la mitad con agua limpia.",
                "Agregar caldo sulfocálcico y jabón potásico mezclando suavemente.",
                "Completar los 20 L y aplicar en horas de la mañana."
            ),
            organicApplication = "Asperjar cubriendo el envés de las hojas entre 07:00 y 09:30 AM.",
            chemicalDosage = "20 ml por mochila de 20 L",
            chemicalFrequency = "Cada 10 a 14 días según presión",
            preHarvestDays = 14,
            chemicalSafety = "Usar guantes, mascarilla y no asperjar en floración activa.",
            culturalPrevention = listOf(
                "Evitar siembras demasiado densas para mejorar ventilación.",
                "Retirar hojas bajeras muy afectadas y enterrar rastrojos."
            ),
            isFromCloudAi = true
        )
        val aiReady = DiagnosisPdfReportGenerator.generateDiagnosisPdfReport(
            context = context,
            diagnosis = habaDiagnosis,
            creatorCredit = "Jark'a Yapu · Provincia Aroma",
            customLogoPath = null,
            backendFactory = { createTestBackend() }
        )
        val aiFile = File(aiReady.filePath)
        assertTrue("PDF IA debe existir", aiFile.exists() && aiFile.length() > 20L)
        val aiHeader = aiFile.inputStream().use { it.readNBytes(5).decodeToString() }
        assertTrue("Archivo IA debe tener cabecera %PDF-", aiHeader == "%PDF-")
        assertTrue(aiReady.fileName.startsWith("jarka_yapu_haba_"))
        assertTrue("Debe renderizar páginas para Haba", renderedPages.isNotEmpty())

        localFile.delete()
        aiFile.delete()
        Unit
    }

    @Test
    fun `bolivia locations cover all 9 departments and default to La Paz Aroma`() {
        assertEquals(9, BoliviaLocations.departamentos.size)
        val defaultDep = BoliviaLocations.findDepartamento(BoliviaLocations.DEFAULT_DEPARTMENT_ID)
        val defaultProv = BoliviaLocations.findProvincia(BoliviaLocations.DEFAULT_PROVINCE_ID)
        assertEquals("La Paz", defaultDep.nombre)
        assertEquals("Aroma", defaultProv.nombre)
        assertEquals(PisoEcologico.ALTIPLANO, defaultProv.pisoEcologico)
        assertTrue(BoliviaLocations.departamentos.all { it.provincias.isNotEmpty() })
    }

    @Test
    fun `open meteo and nasa power parsers build valid weather and soil reports`() {
        val dep = BoliviaLocations.findDepartamento("la_paz")
        val prov = BoliviaLocations.findProvincia("lp_aroma")

        val sampleOpenMeteo = """
            {
              "current": {
                "temperature_2m": 9.4,
                "relative_humidity_2m": 52,
                "precipitation": 0.0,
                "wind_speed_10m": 29.5
              },
              "daily": {
                "temperature_2m_min": [-1.8],
                "temperature_2m_max": [15.2],
                "precipitation_sum": [0.2]
              }
            }
        """.trimIndent()
        val weather = ClimaBoliviaService().parseOpenMeteoResponse(sampleOpenMeteo, dep, prov)
        assertEquals(prov.latitud, weather.latitude, 0.001)
        assertEquals(prov.longitud, weather.longitude, 0.001)
        assertTrue(weather.timestamp > 0L)
        assertEquals(9.4, weather.currentTempC, 0.01)
        assertEquals(-1.8, weather.minTempC, 0.01)
        assertEquals(UrgencyLevel.ALTO, weather.overallRisk)
        assertTrue(weather.alerts.any { it.contains("Helada", ignoreCase = true) })
        assertTrue(weather.alerts.any { it.contains("Vientos fuertes", ignoreCase = true) })
        assertFalse(weather.isOfflineFallback)

        val sampleNasaPower = """
            {
              "parameters": {
                "ALLSKY_SFC_SW_DWN": { "units": "MJ/m^2/day" }
              },
              "properties": {
                "parameter": {
                  "GWETTOP": { "20250314": 0.24, "20250315": -999.0 },
                  "GWETROOT": { "20250314": 0.35, "20250315": -999.0 },
                  "TS": { "20250314": 12.6, "20250315": -999.0 },
                  "ALLSKY_SFC_SW_DWN": { "20250314": 21.6, "20250315": -999.0 }
                }
              }
            }
        """.trimIndent()
        val soil = NasaSueloService().parseNasaPowerResponse(sampleNasaPower, dep, prov)
        assertEquals(prov.latitud, soil.latitude, 0.001)
        assertEquals(prov.longitud, soil.longitude, 0.001)
        assertTrue(soil.timestamp > 0L)
        assertEquals("14/03/2025", soil.observationDate)
        assertEquals(24, soil.surfaceMoisturePct)
        assertEquals(35, soil.rootZoneMoisturePct)
        assertEquals(12.6, soil.soilTempC, 0.01)
        assertEquals(6.0, soil.solarRadiationKwh, 0.05)
        assertEquals(UrgencyLevel.ALTO, soil.riskLevel)
        assertTrue(soil.conservationPlanSteps.any { it.contains("Thola", ignoreCase = true) })
        assertFalse(soil.isOfflineFallback)
    }

    @Test
    fun `end to end location selection weather soil diagnosis save to parcela and pdf export`() {
        composeRule.waitForIdle()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = JarkaYapuDatabase.getInstance(context)

        // 1. Seleccionar ubicación territorial nacional (Cochabamba) y parcela propia
        composeRule.onNodeWithTag("topbar_location_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("loc_department_selector"))
        composeRule.onNodeWithTag("loc_department_selector").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("loc_dept_option_cochabamba").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("parcela_name_input"))
        composeRule.onNodeWithTag("parcela_name_input").performTextReplacement("Parcela Cochabamba QA")
        composeRule.waitForIdle()

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("save_location_button"))
        composeRule.onNodeWithTag("save_location_button").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("nav_diagnostico").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        // Confirmar que existe una única ubicación agrícola activa y coincide en Open-Meteo / NASA POWER
        val activeLoc = runBlocking {
            LocationRepository.getInstance(context).ensureInitialized()
        }
        assertEquals("cochabamba", activeLoc.departmentId)
        assertEquals("Parcela Cochabamba QA", activeLoc.parcelaName)

        // Poblar caché real en Room usando los DTO de Open-Meteo y NASA POWER para esas mismas coordenadas
        val now = System.currentTimeMillis()
        val weatherForecast = OpenMeteoService().mapDtoToDomain(
            dto = WeatherResponseDto(
                latitude = activeLoc.latitude,
                longitude = activeLoc.longitude,
                timezone = "America/La_Paz",
                current = CurrentWeatherDto(
                    time = "2026-03-15T10:00",
                    temperature2m = 18.4,
                    relativeHumidity2m = 62,
                    apparentTemperature = 18.0,
                    precipitation = 0.0,
                    rain = 0.0,
                    weatherCode = 1,
                    windSpeed10m = 11.0,
                    windDirection10m = 90,
                    windGusts10m = 18.0
                ),
                hourly = HourlyWeatherDto(
                    time = listOf("2026-03-15T10:00", "2026-03-15T11:00"),
                    temperature2m = listOf(18.4, 19.6),
                    relativeHumidity2m = listOf(62, 58),
                    precipitationProbability = listOf(10, 15),
                    precipitation = listOf(0.0, 0.0),
                    windSpeed10m = listOf(11.0, 12.0),
                    windGusts10m = listOf(18.0, 19.0)
                ),
                daily = DailyWeatherDto(
                    time = listOf("2026-03-15", "2026-03-16"),
                    temperature2mMax = listOf(22.5, 23.0),
                    temperature2mMin = listOf(8.2, 7.8),
                    precipitationSum = listOf(1.2, 0.4),
                    precipitationProbabilityMax = listOf(25, 20),
                    windSpeed10mMax = listOf(16.0, 15.0),
                    windGusts10mMax = listOf(24.0, 22.0),
                    et0FaoEvapotranspiration = listOf(4.1, 4.3),
                    sunrise = listOf("2026-03-15T06:22", "2026-03-16T06:22"),
                    sunset = listOf("2026-03-15T18:34", "2026-03-16T18:33"),
                    weatherCode = listOf(1, 2)
                )
            ),
            location = activeLoc,
            fetchedAtMillis = now
        )
        val soilSeries = NasaPowerService().mapDtoToDomain(
            dto = NasaPowerResponseDto(
                parameters = mapOf(
                    "ALLSKY_SFC_SW_DWN" to NasaPowerParameterMetaDto(units = "MJ/m^2/day")
                ),
                header = NasaPowerHeaderDto(fillValue = -999.0, start = "20260213", end = "20260314"),
                properties = NasaPowerPropertiesDto(
                    parameter = mapOf(
                        "GWETTOP" to mapOf("20260313" to 0.42, "20260314" to 0.44),
                        "GWETROOT" to mapOf("20260313" to 0.51, "20260314" to 0.52),
                        "TS" to mapOf("20260313" to 19.1, "20260314" to 19.8),
                        "ALLSKY_SFC_SW_DWN" to mapOf("20260313" to 20.5, "20260314" to 21.2),
                        "PRECTOTCORR" to mapOf("20260313" to 2.1, "20260314" to 0.6),
                        "T2M" to mapOf("20260313" to 16.5, "20260314" to 17.2),
                        "RH2M" to mapOf("20260313" to 64.0, "20260314" to 61.0)
                    )
                )
            ),
            location = activeLoc,
            period = NasaPowerPeriod.DAYS_30,
            fetchedAtMillis = now
        )
        val moshi = OpenMeteoService.moshi
        runBlocking {
            db.weatherCacheDao().upsert(
                WeatherCacheEntity(
                    locationKey = weatherForecast.locationKey,
                    locationId = weatherForecast.locationId,
                    departmentName = weatherForecast.departmentName,
                    provinceName = weatherForecast.provinceName,
                    municipalityName = weatherForecast.municipalityName,
                    communityName = weatherForecast.communityName,
                    parcelaName = weatherForecast.parcelaName,
                    latitude = weatherForecast.queriedLatitude,
                    longitude = weatherForecast.queriedLongitude,
                    fetchedAtMillis = weatherForecast.fetchedAtMillis,
                    validUntilMillis = weatherForecast.validUntilMillis,
                    sourceName = weatherForecast.sourceName,
                    timezone = weatherForecast.timezone,
                    currentTempC = weatherForecast.current.temperatureC,
                    apparentTempC = weatherForecast.current.apparentTemperatureC,
                    humidityPct = weatherForecast.current.relativeHumidityPct,
                    precipitationMm = weatherForecast.current.precipitationMm,
                    windSpeedKmh = weatherForecast.current.windSpeedKmh,
                    windGustsKmh = weatherForecast.current.windGustsKmh,
                    forecastJson = moshi.adapter(AgriculturalWeatherForecast::class.java).toJson(weatherForecast)
                )
            )
            db.nasaPowerCacheDao().upsert(
                NasaPowerCacheEntity(
                    cellPeriodKey = soilSeries.cellPeriodKey,
                    locationId = soilSeries.locationId,
                    departmentName = soilSeries.departmentName,
                    provinceName = soilSeries.provinceName,
                    municipalityName = soilSeries.municipalityName,
                    communityName = soilSeries.communityName,
                    parcelaName = soilSeries.parcelaName,
                    latitude = soilSeries.queriedLatitude,
                    longitude = soilSeries.queriedLongitude,
                    periodDays = soilSeries.periodDays,
                    fetchedAtMillis = soilSeries.fetchedAtMillis,
                    latestObservationDateIso = soilSeries.latestObservationDateIso,
                    seriesJson = moshi.adapter(NasaPowerAgroSeries::class.java).toJson(soilSeries)
                )
            )
        }

        // 2. Consultar Clima (Open-Meteo en caché) con coordenadas de la ubicación activa
        composeRule.mainClock.advanceTimeBy(4_500L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_clima").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("climate_screen_list").performScrollToNode(hasTestTag("weather_empty_card"))
        composeRule.onNodeWithTag("refresh_open_meteo_button").performScrollTo().performClick()
        waitAndScrollToTag("climate_screen_list", "weather_live_card")
        val weatherCoords = String.format(Locale.US, "%.4f", activeLoc.latitude)
        assertTrue(
            composeRule.onAllNodes(
                hasAnyAncestor(hasTestTag("weather_live_card")) and hasText(weatherCoords, substring = true)
            ).fetchSemanticsNodes().isNotEmpty()
        )

        // 3. Consultar Suelo (NASA POWER 30d) con las mismas coordenadas y comprobar cero datos obsoletos al cambiar período
        composeRule.onNodeWithTag("nav_suelos").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("soil_screen_list").performScrollToNode(hasTestTag("refresh_nasa_power_button"))
        composeRule.onNodeWithTag("refresh_nasa_power_button").performScrollTo().performClick()
        waitAndScrollToTag("soil_screen_list", "nasa_telemetry_card")
        assertTrue(
            composeRule.onAllNodes(
                hasAnyAncestor(hasTestTag("nasa_telemetry_card")) and hasText(activeLoc.municipalityName, substring = true)
            ).fetchSemanticsNodes().isNotEmpty()
        )
        composeRule.onNodeWithTag("soil_screen_list").performScrollToNode(hasTestTag("period_chip_7"))
        composeRule.onNodeWithTag("period_chip_7").performScrollTo().performClick()
        waitAndScrollToTag("soil_screen_list", "nasa_empty_card")
        assertTrue(composeRule.onAllNodesWithTag("nasa_telemetry_card").fetchSemanticsNodes().isEmpty())

        // Verificar que consultar otra ubicación en Bloque 2 (Santa Cruz) muestra su sección separada
        // sin borrar ni sobrescribir el clima activo de Mi ubicación actual (Cochabamba)
        composeRule.onNodeWithTag("nav_clima").performClick()
        composeRule.waitForIdle()
        waitAndScrollToTag("climate_screen_list", "department_selector")
        composeRule.onNodeWithTag("department_selector").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dept_option_santa_cruz").performScrollTo().performClick()
        composeRule.waitForIdle()
        waitAndScrollToTag("climate_screen_list", "consult_other_weather_button")
        composeRule.onNodeWithTag("consult_other_weather_button").performScrollTo().performClick()
        waitAndScrollToTag("climate_screen_list", "explored_weather_empty_card")
        waitAndScrollToTag("climate_screen_list", "weather_live_card")
        assertTrue(
            composeRule.onAllNodes(
                hasAnyAncestor(hasTestTag("weather_live_card")) and hasText(weatherCoords, substring = true)
            ).fetchSemanticsNodes().isNotEmpty()
        )

        // 4. Realizar diagnóstico -> Guardar en Mi Parcela -> Generar PDF -> Verificar en Cuaderno
        composeRule.onNodeWithTag("nav_diagnostico").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tab_local_offline").performClick()
        composeRule.waitForIdle()

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("diagnosis_card_quinua_kcona_kcona"))
        composeRule.onNodeWithTag("diagnosis_card_quinua_kcona_kcona").performClick()
        composeRule.waitForIdle()

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("save_to_parcela_button"))
        composeRule.onNodeWithTag("save_to_parcela_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Guardar").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Guardado en Mi Parcela", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.mainClock.advanceTimeBy(5_000L)
        composeRule.waitForIdle()

        DiagnosisPdfReportGenerator.defaultBackendFactory = {
            object : DiagnosisPdfReportGenerator.PdfPageBackend {
                private val pageBitmaps = mutableListOf<Bitmap>()

                override fun beginPage(width: Int, height: Int, pageNumber: Int): Canvas {
                    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    pageBitmaps.add(bmp)
                    return Canvas(bmp)
                }

                override fun endPage() = Unit

                override fun writeTo(output: java.io.OutputStream) {
                    output.write("%PDF-1.4\n%JarkaYapuE2E:${pageBitmaps.size}\n%%EOF\n".toByteArray())
                }

                override fun close() {
                    pageBitmaps.forEach { runCatching { it.recycle() } }
                    pageBitmaps.clear()
                }
            }
        }
        try {
            composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("generate_pdf_report_button"))
            composeRule.onNodeWithTag("generate_pdf_report_button").performScrollTo().performClick()
            composeRule.waitUntil(timeoutMillis = 8_000) {
                composeRule.onAllNodesWithTag("pdf_save_button").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("pdf_save_button").assertIsDisplayed()
            composeRule.onNodeWithTag("pdf_close_button").performClick()
            composeRule.waitForIdle()
        } finally {
            DiagnosisPdfReportGenerator.resetDefaultBackendForTest()
        }

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("back_from_diagnosis_button"))
        composeRule.onNodeWithTag("back_from_diagnosis_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nav_cuaderno").performClick()
        composeRule.waitForIdle()
        waitAndScrollToTag("notebook_screen_list", "tab_notebook_parcels")
        composeRule.onNodeWithTag("tab_notebook_parcels").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            runCatching {
                composeRule.onNodeWithTag("notebook_screen_list")
                    .performScrollToNode(hasText("Polilla de la quinua", substring = true))
            }
            composeRule.onAllNodesWithText("Polilla de la quinua", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(
            composeRule.onAllNodesWithText("Polilla de la quinua", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        )
    }

    @Test
    fun `offline mode operates without network and prevents simulated weather or soil data`() {
        composeRule.waitForIdle()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = JarkaYapuDatabase.getInstance(context)
        runBlocking {
            db.weatherCacheDao().deleteOlderThan(Long.MAX_VALUE)
            db.nasaPowerCacheDao().clearAll()
        }

        // Modo Campo Offline activo por defecto: el escáner IA solicita activar modo online
        composeRule.onNodeWithTag("tab_ai_online").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("enable_online_mode_button").assertIsDisplayed()

        // En Clima sin caché Room debe mostrarse estado vacío honesto (nunca datos simulados)
        composeRule.onNodeWithTag("nav_clima").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("climate_screen_list").performScrollToNode(hasTestTag("refresh_open_meteo_button"))
        composeRule.onNodeWithTag("refresh_open_meteo_button").performScrollTo().performClick()
        waitAndScrollToTag("climate_screen_list", "weather_empty_card")
        assertTrue(composeRule.onAllNodesWithTag("weather_live_card").fetchSemanticsNodes().isEmpty())

        // En Suelos sin caché Room debe mostrarse estado vacío honesto (nunca datos estáticos de Aroma)
        composeRule.onNodeWithTag("nav_suelos").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("soil_screen_list").performScrollToNode(hasTestTag("refresh_nasa_power_button"))
        composeRule.onNodeWithTag("refresh_nasa_power_button").performScrollTo().performClick()
        waitAndScrollToTag("soil_screen_list", "nasa_empty_card")
        assertTrue(composeRule.onAllNodesWithTag("nasa_telemetry_card").fetchSemanticsNodes().isEmpty())
    }
}
