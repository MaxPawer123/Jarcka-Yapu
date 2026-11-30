package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WeatherCacheDao {

    @Query("SELECT * FROM weather_forecast_cache WHERE location_key = :locationKey LIMIT 1")
    fun observeByLocationKey(locationKey: String): Flow<WeatherCacheEntity?>

    @Query("SELECT * FROM weather_forecast_cache WHERE location_key = :locationKey LIMIT 1")
    suspend fun getByLocationKey(locationKey: String): WeatherCacheEntity?

    @Query(
        "SELECT * FROM weather_forecast_cache " +
            "WHERE location_id = :locationId " +
            "ORDER BY fetched_at_millis DESC LIMIT 1"
    )
    suspend fun getLatestByLocationId(locationId: String): WeatherCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WeatherCacheEntity)

    @Query("DELETE FROM weather_forecast_cache WHERE location_key = :locationKey")
    suspend fun deleteByLocationKey(locationKey: String)

    @Query("DELETE FROM weather_forecast_cache WHERE fetched_at_millis < :cutoffMillis")
    suspend fun deleteOlderThan(cutoffMillis: Long)
}
