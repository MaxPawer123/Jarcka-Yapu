package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.model.CostEntryEntity
import com.example.model.Crop
import com.example.model.Diagnosis
import com.example.model.ExpenseRecord
import com.example.model.JarkaRoomConverters
import com.example.model.Pest
import com.example.model.SavedDiagnosisEntity
import com.example.model.SoilReport
import com.example.model.Treatment
import com.example.model.WeatherAlert
import com.example.model.WeatherReport

@Database(
    entities = [
        Crop::class,
        Pest::class,
        Treatment::class,
        Diagnosis::class,
        ExpenseRecord::class,
        WeatherAlert::class,
        SavedDiagnosisEntity::class,
        CostEntryEntity::class,
        WeatherReport::class,
        SoilReport::class,
        AgriculturalLocationEntity::class,
        CustomCommunityEntity::class,
        WeatherCacheEntity::class,
        NasaPowerCacheEntity::class
    ],
    version = 9,
    exportSchema = false
)
@TypeConverters(JarkaRoomConverters::class)
abstract class JarkaYapuDatabase : RoomDatabase() {
    abstract fun jarkaYapuDao(): JarkaYapuDao
    abstract fun savedDiagnosisDao(): SavedDiagnosisDao
    abstract fun costEntryDao(): CostEntryDao
    abstract fun weatherReportDao(): WeatherReportDao
    abstract fun soilReportDao(): SoilReportDao
    abstract fun locationDao(): LocationDao
    abstract fun weatherCacheDao(): WeatherCacheDao
    abstract fun nasaPowerCacheDao(): NasaPowerCacheDao

    companion object {
        @Volatile
        private var INSTANCE: JarkaYapuDatabase? = null

        private fun hasColumn(db: SupportSQLiteDatabase, tableName: String, columnName: String): Boolean {
            db.query("PRAGMA table_info(`$tableName`)").use { cursor ->
                val nameIndex = cursor.getColumnIndex("name")
                while (cursor.moveToNext()) {
                    if (nameIndex >= 0 && cursor.getString(nameIndex) == columnName) {
                        return true
                    }
                }
            }
            return false
        }

        private fun addColumnIfMissing(
            db: SupportSQLiteDatabase,
            tableName: String,
            columnName: String,
            columnDefinition: String
        ) {
            if (!hasColumn(db, tableName, columnName)) {
                db.execSQL("ALTER TABLE `$tableName` ADD COLUMN `$columnName` $columnDefinition")
            }
        }

        private fun ensureV6SchemaPreservingData(db: SupportSQLiteDatabase) {
            db.execSQL(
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
            db.execSQL(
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
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_pests_crop_id` ON `pests` (`crop_id`)")
            db.execSQL(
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
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_treatments_pest_id` ON `treatments` (`pest_id`)")

            db.execSQL(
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
            addColumnIfMissing(db, "diagnoses", "parcela_name", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "diagnoses", "municipality", "TEXT NOT NULL DEFAULT 'SICA_SICA'")
            addColumnIfMissing(db, "diagnoses", "crop_id", "TEXT")
            addColumnIfMissing(db, "diagnoses", "crop_name", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "diagnoses", "pest_id", "TEXT")
            addColumnIfMissing(db, "diagnoses", "common_name", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "diagnoses", "local_name", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "diagnoses", "scientific_name", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "diagnoses", "category", "TEXT NOT NULL DEFAULT 'HONGO_ENFERMEDAD'")
            addColumnIfMissing(db, "diagnoses", "urgency", "TEXT NOT NULL DEFAULT 'MEDIO'")
            addColumnIfMissing(db, "diagnoses", "observed_symptoms", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "diagnoses", "recommended_organic", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "diagnoses", "recommended_chemical", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "diagnoses", "cross_climate_alert", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "diagnoses", "harvest_impact_alert", "TEXT NOT NULL DEFAULT 'Monitorear la parcela para evitar pérdida de rendimiento.'")
            addColumnIfMissing(db, "diagnoses", "organic_ingredients", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "diagnoses", "organic_steps", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "diagnoses", "organic_application", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "diagnoses", "chemical_dosage", "TEXT NOT NULL DEFAULT 'Según etiqueta para mochila de 20 L'")
            addColumnIfMissing(db, "diagnoses", "chemical_frequency", "TEXT NOT NULL DEFAULT 'Cada 10 a 14 días según severidad'")
            addColumnIfMissing(db, "diagnoses", "pre_harvest_days", "INTEGER NOT NULL DEFAULT 15")
            addColumnIfMissing(db, "diagnoses", "chemical_safety", "TEXT NOT NULL DEFAULT 'Usar guantes, mascarilla y respetar el tiempo de carencia.'")
            addColumnIfMissing(db, "diagnoses", "cultural_prevention", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "diagnoses", "reference_res_key", "TEXT")
            addColumnIfMissing(db, "diagnoses", "photo_uri", "TEXT")
            addColumnIfMissing(db, "diagnoses", "is_from_cloud_ai", "INTEGER NOT NULL DEFAULT 0")
            addColumnIfMissing(db, "diagnoses", "created_at_millis", "INTEGER NOT NULL DEFAULT 0")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_diagnoses_crop_id` ON `diagnoses` (`crop_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_diagnoses_pest_id` ON `diagnoses` (`pest_id`)")

            db.execSQL(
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
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_records_diagnosis_id` ON `expense_records` (`diagnosis_id`)")

            db.execSQL(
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
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_weather_alerts_municipality` ON `weather_alerts` (`municipality`)")

            db.execSQL(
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
            addColumnIfMissing(db, "saved_diagnoses", "diagnosisCode", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "saved_diagnoses", "parcelaName", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "saved_diagnoses", "municipalityName", "TEXT NOT NULL DEFAULT 'Sica Sica'")
            addColumnIfMissing(db, "saved_diagnoses", "cropDisplayName", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "saved_diagnoses", "commonName", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "saved_diagnoses", "localName", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "saved_diagnoses", "scientificName", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "saved_diagnoses", "categoryName", "TEXT NOT NULL DEFAULT 'HONGO_ENFERMEDAD'")
            addColumnIfMissing(db, "saved_diagnoses", "urgencyName", "TEXT NOT NULL DEFAULT 'MEDIO'")
            addColumnIfMissing(db, "saved_diagnoses", "harvestImpactAlert", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "saved_diagnoses", "symptomsJoined", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "saved_diagnoses", "organicName", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "saved_diagnoses", "organicIngredientsJoined", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "saved_diagnoses", "organicStepsJoined", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "saved_diagnoses", "organicApplication", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "saved_diagnoses", "chemicalActive", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "saved_diagnoses", "chemicalDosage", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "saved_diagnoses", "chemicalFrequency", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "saved_diagnoses", "chemicalCarenciaDays", "INTEGER NOT NULL DEFAULT 15")
            addColumnIfMissing(db, "saved_diagnoses", "chemicalSafety", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "saved_diagnoses", "culturalJoined", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "saved_diagnoses", "crossClimateAlert", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "saved_diagnoses", "photoUri", "TEXT")
            addColumnIfMissing(db, "saved_diagnoses", "referenceResKey", "TEXT")
            addColumnIfMissing(db, "saved_diagnoses", "isFromCloudAi", "INTEGER NOT NULL DEFAULT 0")
            addColumnIfMissing(db, "saved_diagnoses", "timestampMillis", "INTEGER NOT NULL DEFAULT 0")

            db.execSQL(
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
            addColumnIfMissing(db, "cost_entries", "parcelaName", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "cost_entries", "cropName", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "cost_entries", "diagnosisTitle", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "cost_entries", "inputName", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "cost_entries", "inputCostBs", "REAL NOT NULL DEFAULT 0.0")
            addColumnIfMissing(db, "cost_entries", "laborDays", "REAL NOT NULL DEFAULT 0.0")
            addColumnIfMissing(db, "cost_entries", "laborDailyRateBs", "REAL NOT NULL DEFAULT 0.0")
            addColumnIfMissing(db, "cost_entries", "totalCostBs", "REAL NOT NULL DEFAULT 0.0")
            addColumnIfMissing(db, "cost_entries", "notes", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "cost_entries", "timestampMillis", "INTEGER NOT NULL DEFAULT 0")

            db.execSQL(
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
            addColumnIfMissing(db, "weather_reports", "weekly_trend_raw", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "weather_reports", "is_offline_fallback", "INTEGER NOT NULL DEFAULT 0")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_weather_reports_department_id` ON `weather_reports` (`department_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_weather_reports_timestamp` ON `weather_reports` (`timestamp`)")

            db.execSQL(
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
            addColumnIfMissing(db, "soil_reports", "weekly_soil_trend_raw", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "soil_reports", "is_offline_fallback", "INTEGER NOT NULL DEFAULT 0")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_soil_reports_department_id` ON `soil_reports` (`department_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_soil_reports_timestamp` ON `soil_reports` (`timestamp`)")
        }

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureV6SchemaPreservingData(db)
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureV6SchemaPreservingData(db)
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureV6SchemaPreservingData(db)
            }
        }

        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureV6SchemaPreservingData(db)
            }
        }

        val MIGRATION_5_6: Migration = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureV6SchemaPreservingData(db)
            }
        }

        val MIGRATION_6_7: Migration = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `agricultural_locations` (
                        `id` TEXT NOT NULL,
                        `department_id` TEXT NOT NULL,
                        `department_name` TEXT NOT NULL,
                        `province_id` TEXT NOT NULL,
                        `province_name` TEXT NOT NULL,
                        `municipality_id` TEXT NOT NULL,
                        `municipality_name` TEXT NOT NULL,
                        `community_id` TEXT,
                        `community_name` TEXT NOT NULL,
                        `parcela_name` TEXT NOT NULL,
                        `latitude` REAL NOT NULL,
                        `longitude` REAL NOT NULL,
                        `altitude_meters` INTEGER,
                        `coordinate_source` TEXT NOT NULL,
                        `ecological_region` TEXT,
                        `is_favorite` INTEGER NOT NULL,
                        `is_active` INTEGER NOT NULL,
                        `updated_at_millis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_agricultural_locations_municipality_id` ON `agricultural_locations` (`municipality_id`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_agricultural_locations_is_active` ON `agricultural_locations` (`is_active`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_agricultural_locations_is_favorite` ON `agricultural_locations` (`is_favorite`)"
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_communities` (
                        `id` TEXT NOT NULL,
                        `municipality_id` TEXT NOT NULL,
                        `province_id` TEXT NOT NULL,
                        `department_id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `latitude` REAL,
                        `longitude` REAL,
                        `altitude_meters` INTEGER,
                        `coordinate_source` TEXT NOT NULL,
                        `created_at_millis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_custom_communities_municipality_id` ON `custom_communities` (`municipality_id`)"
                )

                // Conservar diagnósticos previos agregando metadatos territoriales nacionales
                addColumnIfMissing(db, "saved_diagnoses", "location_id", "TEXT")
                addColumnIfMissing(db, "saved_diagnoses", "department_name", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "saved_diagnoses", "province_name", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "saved_diagnoses", "community_name", "TEXT NOT NULL DEFAULT ''")

                addColumnIfMissing(db, "diagnoses", "location_id", "TEXT")
                addColumnIfMissing(db, "diagnoses", "department_name", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "diagnoses", "province_name", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "diagnoses", "municipality_name_override", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "diagnoses", "community_name", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "diagnoses", "latitude", "REAL")
                addColumnIfMissing(db, "diagnoses", "longitude", "REAL")
            }
        }

        val MIGRATION_7_8: Migration = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `weather_forecast_cache` (
                        `location_key` TEXT NOT NULL,
                        `location_id` TEXT NOT NULL,
                        `department_name` TEXT NOT NULL,
                        `province_name` TEXT NOT NULL,
                        `municipality_name` TEXT NOT NULL,
                        `community_name` TEXT NOT NULL,
                        `parcela_name` TEXT NOT NULL,
                        `latitude` REAL NOT NULL,
                        `longitude` REAL NOT NULL,
                        `fetched_at_millis` INTEGER NOT NULL,
                        `valid_until_millis` INTEGER NOT NULL,
                        `source_name` TEXT NOT NULL,
                        `timezone` TEXT NOT NULL,
                        `current_temp_c` REAL NOT NULL,
                        `apparent_temp_c` REAL NOT NULL,
                        `humidity_pct` INTEGER NOT NULL,
                        `precipitation_mm` REAL NOT NULL,
                        `wind_speed_kmh` REAL NOT NULL,
                        `wind_gusts_kmh` REAL NOT NULL,
                        `forecast_json` TEXT NOT NULL,
                        PRIMARY KEY(`location_key`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_weather_forecast_cache_location_id` ON `weather_forecast_cache` (`location_id`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_weather_forecast_cache_fetched_at_millis` ON `weather_forecast_cache` (`fetched_at_millis`)"
                )
            }
        }

        val MIGRATION_8_9: Migration = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `nasa_power_cache` (
                        `cell_period_key` TEXT NOT NULL,
                        `location_id` TEXT NOT NULL,
                        `department_name` TEXT NOT NULL,
                        `province_name` TEXT NOT NULL,
                        `municipality_name` TEXT NOT NULL,
                        `community_name` TEXT NOT NULL,
                        `parcela_name` TEXT NOT NULL,
                        `latitude` REAL NOT NULL,
                        `longitude` REAL NOT NULL,
                        `period_days` INTEGER NOT NULL,
                        `fetched_at_millis` INTEGER NOT NULL,
                        `latest_observation_date_iso` TEXT NOT NULL,
                        `series_json` TEXT NOT NULL,
                        PRIMARY KEY(`cell_period_key`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_nasa_power_cache_location_id` ON `nasa_power_cache` (`location_id`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_nasa_power_cache_fetched_at_millis` ON `nasa_power_cache` (`fetched_at_millis`)"
                )
            }
        }

        val ALL_MIGRATIONS: Array<Migration> = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
            MIGRATION_7_8,
            MIGRATION_8_9
        )

        fun getInstance(context: Context): JarkaYapuDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    JarkaYapuDatabase::class.java,
                    "jarka_yapu_offline.db"
                )
                    .addMigrations(*ALL_MIGRATIONS)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

