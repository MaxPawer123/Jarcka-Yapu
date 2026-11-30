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
        WeatherCacheEntity::class
    ],
    version = 8,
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

    companion object {
        @Volatile
        private var INSTANCE: JarkaYapuDatabase? = null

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
                db.execSQL("ALTER TABLE `saved_diagnoses` ADD COLUMN `location_id` TEXT")
                db.execSQL("ALTER TABLE `saved_diagnoses` ADD COLUMN `department_name` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `saved_diagnoses` ADD COLUMN `province_name` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `saved_diagnoses` ADD COLUMN `community_name` TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE `diagnoses` ADD COLUMN `location_id` TEXT")
                db.execSQL("ALTER TABLE `diagnoses` ADD COLUMN `department_name` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `diagnoses` ADD COLUMN `province_name` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `diagnoses` ADD COLUMN `municipality_name_override` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `diagnoses` ADD COLUMN `community_name` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `diagnoses` ADD COLUMN `latitude` REAL")
                db.execSQL("ALTER TABLE `diagnoses` ADD COLUMN `longitude` REAL")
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

        fun getInstance(context: Context): JarkaYapuDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    JarkaYapuDatabase::class.java,
                    "jarka_yapu_offline.db"
                )
                    .addMigrations(MIGRATION_6_7, MIGRATION_7_8)
                    .fallbackToDestructiveMigrationFrom(true, 1, 2, 3, 4, 5)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

