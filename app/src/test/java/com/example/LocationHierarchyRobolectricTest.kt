package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.JarkaYapuDatabase
import com.example.data.repository.LocationRepository
import com.example.model.AgriculturalLocation
import com.example.model.CoordinateSource
import com.example.model.Diagnosis
import com.example.model.Municipality
import com.example.model.ProblemCategory
import com.example.model.SavedDiagnosisEntity
import com.example.model.SoilReport
import com.example.model.UrgencyLevel
import com.example.model.WeatherReport
import com.example.model.resolveLegacyMunicipalityOrNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocationHierarchyRobolectricTest {

    @Test
    fun `offline bolivia catalog loads all 9 departments and all 7 Aroma municipalities`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, JarkaYapuDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        val repo = LocationRepository(context, db.locationDao())
        try {
            val catalog = repo.catalog

            assertEquals(9, catalog.departments.size)
            val expectedDeptIds = setOf(
                "la_paz", "cochabamba", "santa_cruz", "oruro",
                "potosi", "chuquisaca", "tarija", "beni", "pando"
            )
            assertEquals(expectedDeptIds, catalog.departments.map { it.id }.toSet())

            // Every department has provinces, and every province has at least one municipality
            catalog.departments.forEach { dept ->
                val provs = catalog.provincesByDepartment[dept.id].orEmpty()
                assertTrue("Department ${dept.name} should have provinces", provs.isNotEmpty())
                provs.forEach { prov ->
                    val muns = catalog.municipalitiesByProvince[prov.id].orEmpty()
                    assertTrue("Province ${prov.name} should have municipalities", muns.isNotEmpty())
                    muns.forEach { mun ->
                        assertTrue("Latitude out of Bolivia bounds for ${mun.name}", mun.latitude in -23.5..-9.0)
                        assertTrue("Longitude out of Bolivia bounds for ${mun.name}", mun.longitude in -70.5..-57.0)
                    }
                }
            }

            // Priority check: La Paz -> Provincia Aroma (7 municipalities)
            val aromaMunicipalities = catalog.municipalitiesByProvince["lp_aroma"].orEmpty()
            assertEquals(7, aromaMunicipalities.size)
            val aromaNames = aromaMunicipalities.map { it.name }.toSet()
            assertEquals(
                setOf("Sica Sica", "Umala", "Ayo Ayo", "Calamarca", "Patacamaya", "Colquencha", "Collana"),
                aromaNames
            )
        } finally {
            repo.shutdownForTest()
            db.close()
        }
    }

    @Test
    fun `legacy aroma resolution maps only the 4 base municipalities and never silently falls back to Sica Sica`() {
        assertEquals(Municipality.SICA_SICA, resolveLegacyMunicipalityOrNull("mun_lp_aroma_sica_sica", "Sica Sica"))
        assertEquals(Municipality.PATACAMAYA, resolveLegacyMunicipalityOrNull("mun_lp_aroma_patacamaya", "Patacamaya"))
        assertEquals(Municipality.AYO_AYO, resolveLegacyMunicipalityOrNull("mun_lp_aroma_ayo_ayo", "Ayo Ayo"))
        assertEquals(Municipality.UMALA, resolveLegacyMunicipalityOrNull("mun_lp_aroma_umala", "Umala"))

        // Municipalities without offline Aroma fichas MUST return null (no silent Sica Sica substitution)
        assertNull(resolveLegacyMunicipalityOrNull("mun_lp_aroma_calamarca", "Calamarca"))
        assertNull(resolveLegacyMunicipalityOrNull("mun_lp_aroma_colquencha", "Colquencha"))
        assertNull(resolveLegacyMunicipalityOrNull("mun_lp_aroma_collana", "Collana"))
        assertNull(resolveLegacyMunicipalityOrNull("mun_scz_montero", "Montero"))
        assertNull(resolveLegacyMunicipalityOrNull("mun_chq_sucre", "Sucre"))
    }

    @Test
    fun `manual community registration and active location persist across Room reopen and support favorites`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_location_persistence_${System.currentTimeMillis()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        val prefsName = "jarka_yapu_prefs"
        context.getSharedPreferences(prefsName, Context.MODE_PRIVATE).edit().clear().commit()

        val firstDb = Room.databaseBuilder(context, JarkaYapuDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()

        var savedLocationId = ""
        val repo1 = LocationRepository(context, firstDb.locationDao())
        try {
            repo1.ensureInitialized()

            val calamarca = repo1.catalog.findMunicipality("mun_lp_aroma_calamarca")
            assertNotNull(calamarca)

            val createdCommunity = repo1.registerManualCommunity(
                municipality = calamarca!!,
                communityName = "Comunidad Vilaque",
                latitude = -16.921,
                longitude = -68.114,
                altitudeMeters = 3980,
                coordinateSource = CoordinateSource.MANUAL_INPUT
            )
            assertTrue(createdCommunity.isCustomUserRegistered)

            val customList = repo1.getCommunitiesSnapshot(calamarca.id)
            assertTrue(customList.any { it.id == createdCommunity.id && it.name == "Comunidad Vilaque" })

            val targetLoc = AgriculturalLocation(
                id = "loc_test_calamarca_vilaque",
                departmentId = "la_paz",
                departmentName = "La Paz",
                provinceId = "lp_aroma",
                provinceName = "Aroma",
                municipalityId = calamarca.id,
                municipalityName = calamarca.name,
                communityName = createdCommunity.name,
                parcelaName = "Parcela Vilaque Alto",
                latitude = -16.921,
                longitude = -68.114,
                altitudeMeters = 3980,
                coordinateSource = CoordinateSource.MANUAL_INPUT,
                ecologicalRegion = "Altiplano",
                communityId = createdCommunity.id,
                isFavorite = true,
                isActive = true
            )
            val saved = repo1.saveAndActivateLocation(targetLoc)
            savedLocationId = saved.id
            assertFalse(saved.hasLocalAromaFicha)
            assertNull(saved.legacyMunicipalityOrNull())
        } finally {
            repo1.shutdownForTest()
            firstDb.close()
        }

        // Reopen DB to simulate app restart
        val reopenedDb = Room.databaseBuilder(context, JarkaYapuDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        val repo2 = LocationRepository(context, reopenedDb.locationDao())
        try {
            val restoredActive = repo2.ensureInitialized()
            assertEquals(savedLocationId, restoredActive.id)
            assertEquals("Calamarca", restoredActive.municipalityName)
            assertEquals("Comunidad Vilaque", restoredActive.communityName)
            assertEquals("Parcela Vilaque Alto", restoredActive.parcelaName)
            assertTrue(restoredActive.isFavorite)
            assertFalse(restoredActive.hasLocalAromaFicha)

            // Verify custom community also survived restart
            val persistedCommunities = repo2.getCommunitiesSnapshot("mun_lp_aroma_calamarca")
            assertTrue(persistedCommunities.any { it.name == "Comunidad Vilaque" && it.isCustomUserRegistered })

            // Toggle favorite off and verify
            repo2.toggleFavorite(savedLocationId, false)
            val updatedRow = reopenedDb.locationDao().getLocationById(savedLocationId)
            assertNotNull(updatedRow)
            assertFalse(updatedRow!!.isFavorite)
        } finally {
            repo2.shutdownForTest()
            reopenedDb.close()
            dbFile.delete()
        }
    }

    @Test
    fun `room MIGRATION_6_7 preserves all v6 records and enables v7 territorial tables`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_migration_6_7_${System.currentTimeMillis()}.db"
        val dbFile: File = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        // Create authentic Room v6 schema with pre-existing farmer records
        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { legacy ->
            legacy.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `crops` (
                    `id` TEXT NOT NULL,
                    `name` TEXT NOT NULL,
                    `scientific_name` TEXT NOT NULL,
                    `local_name` TEXT NOT NULL,
                    `altitude_range` TEXT NOT NULL,
                    `soil_preference` TEXT NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            legacy.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `pests` (
                    `id` TEXT NOT NULL,
                    `crop_id` TEXT NOT NULL,
                    `common_name` TEXT NOT NULL,
                    `local_name` TEXT NOT NULL,
                    `scientific_name` TEXT NOT NULL,
                    `category` TEXT NOT NULL,
                    `urgency` TEXT NOT NULL,
                    `key_symptoms` TEXT NOT NULL,
                    `harvest_impact_alert` TEXT NOT NULL,
                    `cultural_prevention` TEXT NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`crop_id`) REFERENCES `crops`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            legacy.execSQL("CREATE INDEX IF NOT EXISTS `index_pests_crop_id` ON `pests` (`crop_id`)")
            legacy.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `treatments` (
                    `id` TEXT NOT NULL,
                    `pest_id` TEXT NOT NULL,
                    `is_organic` INTEGER NOT NULL,
                    `title` TEXT NOT NULL,
                    `active_ingredient_or_inputs` TEXT NOT NULL,
                    `dosage_per_20l` TEXT NOT NULL,
                    `preparation_steps` TEXT NOT NULL,
                    `application_guide` TEXT NOT NULL,
                    `frequency` TEXT NOT NULL,
                    `pre_harvest_days` INTEGER NOT NULL,
                    `safety_note` TEXT NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`pest_id`) REFERENCES `pests`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            legacy.execSQL("CREATE INDEX IF NOT EXISTS `index_treatments_pest_id` ON `treatments` (`pest_id`)")
            legacy.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `diagnoses` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `parcela_name` TEXT NOT NULL,
                    `municipality` TEXT NOT NULL,
                    `crop_id` TEXT,
                    `crop_name` TEXT NOT NULL,
                    `pest_id` TEXT,
                    `common_name` TEXT NOT NULL,
                    `local_name` TEXT NOT NULL,
                    `scientific_name` TEXT NOT NULL,
                    `category` TEXT NOT NULL,
                    `urgency` TEXT NOT NULL,
                    `observed_symptoms` TEXT NOT NULL,
                    `recommended_organic` TEXT NOT NULL,
                    `recommended_chemical` TEXT NOT NULL,
                    `cross_climate_alert` TEXT NOT NULL,
                    `harvest_impact_alert` TEXT NOT NULL,
                    `organic_ingredients` TEXT NOT NULL,
                    `organic_steps` TEXT NOT NULL,
                    `organic_application` TEXT NOT NULL,
                    `chemical_dosage` TEXT NOT NULL,
                    `chemical_frequency` TEXT NOT NULL,
                    `pre_harvest_days` INTEGER NOT NULL,
                    `chemical_safety` TEXT NOT NULL,
                    `cultural_prevention` TEXT NOT NULL,
                    `reference_res_key` TEXT,
                    `photo_uri` TEXT,
                    `is_from_cloud_ai` INTEGER NOT NULL,
                    `created_at_millis` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            legacy.execSQL("CREATE INDEX IF NOT EXISTS `index_diagnoses_crop_id` ON `diagnoses` (`crop_id`)")
            legacy.execSQL("CREATE INDEX IF NOT EXISTS `index_diagnoses_pest_id` ON `diagnoses` (`pest_id`)")
            legacy.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `expense_records` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `diagnosis_id` INTEGER,
                    `parcela_name` TEXT NOT NULL,
                    `crop_name` TEXT NOT NULL,
                    `treatment_name` TEXT NOT NULL,
                    `input_name` TEXT NOT NULL,
                    `input_cost_bs` REAL NOT NULL,
                    `labor_days` REAL NOT NULL,
                    `labor_daily_rate_bs` REAL NOT NULL,
                    `total_cost_bs` REAL NOT NULL,
                    `notes` TEXT NOT NULL,
                    `recorded_at_millis` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            legacy.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_records_diagnosis_id` ON `expense_records` (`diagnosis_id`)")
            legacy.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `weather_alerts` (
                    `id` TEXT NOT NULL,
                    `municipality` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `hazard_type` TEXT NOT NULL,
                    `risk_level` TEXT NOT NULL,
                    `window_label` TEXT NOT NULL,
                    `min_temp_c` INTEGER NOT NULL,
                    `wind_kmh` INTEGER NOT NULL,
                    `rain_probability_pct` INTEGER NOT NULL,
                    `detail` TEXT NOT NULL,
                    `crop_recommendation` TEXT NOT NULL,
                    `cached_at_millis` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            legacy.execSQL("CREATE INDEX IF NOT EXISTS `index_weather_alerts_municipality` ON `weather_alerts` (`municipality`)")
            legacy.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `saved_diagnoses` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `diagnosisCode` TEXT NOT NULL,
                    `parcelaName` TEXT NOT NULL,
                    `municipalityName` TEXT NOT NULL,
                    `cropDisplayName` TEXT NOT NULL,
                    `commonName` TEXT NOT NULL,
                    `localName` TEXT NOT NULL,
                    `scientificName` TEXT NOT NULL,
                    `categoryName` TEXT NOT NULL,
                    `urgencyName` TEXT NOT NULL,
                    `harvestImpactAlert` TEXT NOT NULL,
                    `symptomsJoined` TEXT NOT NULL,
                    `organicName` TEXT NOT NULL,
                    `organicIngredientsJoined` TEXT NOT NULL,
                    `organicStepsJoined` TEXT NOT NULL,
                    `organicApplication` TEXT NOT NULL,
                    `chemicalActive` TEXT NOT NULL,
                    `chemicalDosage` TEXT NOT NULL,
                    `chemicalFrequency` TEXT NOT NULL,
                    `chemicalCarenciaDays` INTEGER NOT NULL,
                    `chemicalSafety` TEXT NOT NULL,
                    `culturalJoined` TEXT NOT NULL,
                    `crossClimateAlert` TEXT NOT NULL,
                    `photoUri` TEXT,
                    `referenceResKey` TEXT,
                    `isFromCloudAi` INTEGER NOT NULL,
                    `timestampMillis` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            legacy.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `cost_entries` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `parcelaName` TEXT NOT NULL,
                    `cropName` TEXT NOT NULL,
                    `diagnosisTitle` TEXT NOT NULL,
                    `inputName` TEXT NOT NULL,
                    `inputCostBs` REAL NOT NULL,
                    `laborDays` REAL NOT NULL,
                    `laborDailyRateBs` REAL NOT NULL,
                    `totalCostBs` REAL NOT NULL,
                    `notes` TEXT NOT NULL,
                    `timestampMillis` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            legacy.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `weather_reports` (
                    `province_id` TEXT NOT NULL,
                    `department_id` TEXT NOT NULL,
                    `department_name` TEXT NOT NULL,
                    `province_name` TEXT NOT NULL,
                    `piso_ecologico` TEXT NOT NULL,
                    `latitude` REAL NOT NULL,
                    `longitude` REAL NOT NULL,
                    `current_temp_c` REAL NOT NULL,
                    `min_temp_c` REAL NOT NULL,
                    `max_temp_c` REAL NOT NULL,
                    `humidity_pct` INTEGER NOT NULL,
                    `precipitation_mm` REAL NOT NULL,
                    `wind_speed_kmh` REAL NOT NULL,
                    `overall_risk` TEXT NOT NULL,
                    `summary_headline` TEXT NOT NULL,
                    `alerts` TEXT NOT NULL,
                    `crop_recommendations` TEXT NOT NULL,
                    `weekly_trend_raw` TEXT NOT NULL,
                    `timestamp` INTEGER NOT NULL,
                    `is_offline_fallback` INTEGER NOT NULL,
                    PRIMARY KEY(`province_id`)
                )
                """.trimIndent()
            )
            legacy.execSQL("CREATE INDEX IF NOT EXISTS `index_weather_reports_department_id` ON `weather_reports` (`department_id`)")
            legacy.execSQL("CREATE INDEX IF NOT EXISTS `index_weather_reports_timestamp` ON `weather_reports` (`timestamp`)")
            legacy.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `soil_reports` (
                    `province_id` TEXT NOT NULL,
                    `department_id` TEXT NOT NULL,
                    `department_name` TEXT NOT NULL,
                    `province_name` TEXT NOT NULL,
                    `piso_ecologico` TEXT NOT NULL,
                    `latitude` REAL NOT NULL,
                    `longitude` REAL NOT NULL,
                    `observation_date` TEXT NOT NULL,
                    `surface_moisture_pct` INTEGER NOT NULL,
                    `root_zone_moisture_pct` INTEGER NOT NULL,
                    `soil_temp_c` REAL NOT NULL,
                    `solar_radiation_kwh` REAL NOT NULL,
                    `risk_level` TEXT NOT NULL,
                    `soil_status_title` TEXT NOT NULL,
                    `soil_diagnosis_summary` TEXT NOT NULL,
                    `conservation_plan_steps` TEXT NOT NULL,
                    `weekly_soil_trend_raw` TEXT NOT NULL,
                    `timestamp` INTEGER NOT NULL,
                    `is_offline_fallback` INTEGER NOT NULL,
                    PRIMARY KEY(`province_id`)
                )
                """.trimIndent()
            )
            legacy.execSQL("CREATE INDEX IF NOT EXISTS `index_soil_reports_department_id` ON `soil_reports` (`department_id`)")
            legacy.execSQL("CREATE INDEX IF NOT EXISTS `index_soil_reports_timestamp` ON `soil_reports` (`timestamp`)")

            // Insert pre-existing v6 saved diagnosis, diagnosis, cost entry, weather and soil reports
            legacy.execSQL(
                """
                INSERT INTO `saved_diagnoses` (
                    `diagnosisCode`, `parcelaName`, `municipalityName`, `cropDisplayName`,
                    `commonName`, `localName`, `scientificName`, `categoryName`, `urgencyName`,
                    `harvestImpactAlert`, `symptomsJoined`, `organicName`, `organicIngredientsJoined`,
                    `organicStepsJoined`, `organicApplication`, `chemicalActive`, `chemicalDosage`,
                    `chemicalFrequency`, `chemicalCarenciaDays`, `chemicalSafety`, `culturalJoined`,
                    `crossClimateAlert`, `photoUri`, `referenceResKey`, `isFromCloudAi`, `timestampMillis`
                ) VALUES (
                    'legacy_01', 'Parcela Antigua Sica Sica', 'Sica Sica', 'Quinua',
                    'Polilla de la quinua', 'Kcona kcona', 'Eurysacca melanocampta', 'INSECTO_PLAGA', 'ALTO',
                    'Pérdida de grano', 'Larvas en panoja', 'Bt', 'Agua||Bt',
                    'Mezclar', 'Tarde', 'Spinosad', '15 ml', '12 días', 15, 'Guantes', 'Aporque',
                    'Sin helada', NULL, 'img_quinua_ref', 0, 1764000000000
                )
                """.trimIndent()
            )
            legacy.execSQL(
                """
                INSERT INTO `cost_entries` (
                    `parcelaName`, `cropName`, `diagnosisTitle`, `inputName`,
                    `inputCostBs`, `laborDays`, `laborDailyRateBs`, `totalCostBs`, `notes`, `timestampMillis`
                ) VALUES (
                    'Parcela Antigua Sica Sica', 'Quinua', 'Kcona kcona', 'Bt',
                    35.0, 1.0, 90.0, 125.0, 'Registro previo a migración', 1764000000000
                )
                """.trimIndent()
            )
            legacy.execSQL(
                """
                INSERT INTO `diagnoses` (
                    `parcela_name`, `municipality`, `crop_id`, `crop_name`, `pest_id`,
                    `common_name`, `local_name`, `scientific_name`, `category`, `urgency`,
                    `observed_symptoms`, `recommended_organic`, `recommended_chemical`,
                    `cross_climate_alert`, `harvest_impact_alert`, `organic_ingredients`,
                    `organic_steps`, `organic_application`, `chemical_dosage`, `chemical_frequency`,
                    `pre_harvest_days`, `chemical_safety`, `cultural_prevention`,
                    `reference_res_key`, `photo_uri`, `is_from_cloud_ai`, `created_at_millis`
                ) VALUES (
                    'Parcela Antigua Sica Sica', 'SICA_SICA', 'quinua', 'Quinua', 'q1',
                    'Mildiu', 'Qhoñi', 'Peronospora variabilis', 'HONGO_ENFERMEDAD', 'MEDIO',
                    'Manchas foliares', 'Caldo Bordelés', 'Metalaxil',
                    'Humedad alta', 'Defoliación', 'Cal||Sulfato', 'Disolver', 'Mañana',
                    '20 g', '10 días', 14, 'Mascarilla', 'Ventilar surcos',
                    'img_quinua_ref', NULL, 0, 1764000000000
                )
                """.trimIndent()
            )
            legacy.version = 6
        }

        // Open with MIGRATION_6_7 and MIGRATION_7_8 (NO fallbackToDestructiveMigration!)
        val migratedDb = Room.databaseBuilder(context, JarkaYapuDatabase::class.java, dbName)
            .addMigrations(
                JarkaYapuDatabase.MIGRATION_6_7,
                JarkaYapuDatabase.MIGRATION_7_8,
                JarkaYapuDatabase.MIGRATION_8_9
            )
            .allowMainThreadQueries()
            .build()

        var repo: LocationRepository? = null
        try {
            // 1. Verify pre-existing v6 saved_diagnoses survived cleanly
            val savedList = migratedDb.savedDiagnosisDao().observeAll().first()
            assertEquals(1, savedList.size)
            assertEquals("Parcela Antigua Sica Sica", savedList.first().parcelaName)
            assertEquals("Sica Sica", savedList.first().municipalityName)
            assertEquals("", savedList.first().departmentName)

            // 2. Verify pre-existing cost_entries survived
            val costs = migratedDb.costEntryDao().observeAll().first()
            assertEquals(1, costs.size)
            assertEquals(125.0, costs.first().totalCostBs, 0.01)

            // 3. Verify pre-existing diagnoses row survived
            val diagnoses = migratedDb.jarkaYapuDao().observeAllDiagnoses().first()
            assertEquals(1, diagnoses.size)
            assertEquals(Municipality.SICA_SICA, diagnoses.first().municipality)
            assertEquals("Sica Sica", diagnoses.first().effectiveMunicipalityName)

            // 4. Verify new v7 tables & new columns work after migration
            val locationRepo = LocationRepository(context, migratedDb.locationDao())
            repo = locationRepo
            val savedLoc = locationRepo.saveAndActivateLocation(
                AgriculturalLocation(
                    id = "loc_mig_sucre",
                    departmentId = "chuquisaca",
                    departmentName = "Chuquisaca",
                    provinceId = "chq_oropeza",
                    provinceName = "Oropeza",
                    municipalityId = "mun_chq_sucre",
                    municipalityName = "Sucre",
                    communityName = "Yotala",
                    parcelaName = "Parcela Valle",
                    latitude = -19.033,
                    longitude = -65.262,
                    altitudeMeters = 2790,
                    coordinateSource = CoordinateSource.MANUAL_INPUT,
                    ecologicalRegion = "Valle",
                    isFavorite = true,
                    isActive = true
                )
            )
            assertEquals("Sucre", migratedDb.locationDao().getActiveLocation()?.municipalityName)

            val newDiagId = migratedDb.savedDiagnosisDao().insert(
                SavedDiagnosisEntity(
                    diagnosisCode = "v7_01",
                    parcelaName = savedLoc.parcelaName,
                    municipalityName = savedLoc.municipalityName,
                    cropDisplayName = "Papa",
                    commonName = "Tizón tardío",
                    localName = "Q'asawi",
                    scientificName = "Phytophthora infestans",
                    categoryName = ProblemCategory.HONGO_ENFERMEDAD.name,
                    urgencyName = UrgencyLevel.ALTO.name,
                    harvestImpactAlert = "Alerta foliar",
                    symptomsJoined = "Manchas oscuras",
                    organicName = "Caldo Bordelés",
                    organicIngredientsJoined = "Cal",
                    organicStepsJoined = "Mezclar",
                    organicApplication = "Mañana",
                    chemicalActive = "Mancozeb",
                    chemicalDosage = "40 g",
                    chemicalFrequency = "7 días",
                    chemicalCarenciaDays = 14,
                    chemicalSafety = "Guantes",
                    culturalJoined = "Aporque",
                    crossClimateAlert = "Lluvia reciente",
                    photoUri = null,
                    referenceResKey = "img_papa_ref",
                    isFromCloudAi = false,
                    locationId = savedLoc.id,
                    departmentName = savedLoc.departmentName,
                    provinceName = savedLoc.provinceName,
                    communityName = savedLoc.communityName
                )
            )
            assertTrue(newDiagId > 0)
            val allAfter = migratedDb.savedDiagnosisDao().observeAll().first()
            assertEquals(2, allAfter.size)
            assertTrue(allAfter.any { it.municipalityName == "Sucre" && it.departmentName == "Chuquisaca" })
        } finally {
            repo?.shutdownForTest()
            migratedDb.close()
            dbFile.delete()
        }
    }
}
