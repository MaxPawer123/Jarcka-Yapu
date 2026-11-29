package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.LocalAgronomyDataset
import com.example.data.local.JarkaYapuDatabase
import com.example.model.CostEntryEntity
import com.example.model.Diagnosis
import com.example.model.Municipality
import com.example.model.ProblemCategory
import com.example.model.SavedDiagnosisEntity
import com.example.model.UrgencyLevel
import com.example.pdf.DiagnosisPdfReportGenerator
import com.example.ui.screens.toDiagnosisModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppStartupRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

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

        // Navigate across Clima, Suelos, Cuaderno
        composeRule.onNodeWithTag("nav_clima").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_suelos").performClick()
        composeRule.waitForIdle()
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

        // Create a legacy v2 SQLite database with an older schema
        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { legacy ->
            legacy.execSQL("CREATE TABLE IF NOT EXISTS saved_diagnoses (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, commonName TEXT NOT NULL)")
            legacy.version = 2
        }

        val db = Room.databaseBuilder(context, JarkaYapuDatabase::class.java, dbName)
            .fallbackToDestructiveMigration(dropAllTables = true)
            .allowMainThreadQueries()
            .build()
        try {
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
            assertTrue(db.savedDiagnosisDao().observeAll().first().isNotEmpty())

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
}
