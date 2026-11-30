package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "weather_forecast_cache",
    indices = [
        Index(value = ["location_id"]),
        Index(value = ["fetched_at_millis"])
    ]
)
data class WeatherCacheEntity(
    @PrimaryKey
    @ColumnInfo(name = "location_key")
    val locationKey: String,
    @ColumnInfo(name = "location_id")
    val locationId: String,
    @ColumnInfo(name = "department_name")
    val departmentName: String,
    @ColumnInfo(name = "province_name")
    val provinceName: String,
    @ColumnInfo(name = "municipality_name")
    val municipalityName: String,
    @ColumnInfo(name = "community_name")
    val communityName: String,
    @ColumnInfo(name = "parcela_name")
    val parcelaName: String,
    @ColumnInfo(name = "latitude")
    val latitude: Double,
    @ColumnInfo(name = "longitude")
    val longitude: Double,
    @ColumnInfo(name = "fetched_at_millis")
    val fetchedAtMillis: Long,
    @ColumnInfo(name = "valid_until_millis")
    val validUntilMillis: Long,
    @ColumnInfo(name = "source_name")
    val sourceName: String,
    @ColumnInfo(name = "timezone")
    val timezone: String,
    @ColumnInfo(name = "current_temp_c")
    val currentTempC: Double,
    @ColumnInfo(name = "apparent_temp_c")
    val apparentTempC: Double,
    @ColumnInfo(name = "humidity_pct")
    val humidityPct: Int,
    @ColumnInfo(name = "precipitation_mm")
    val precipitationMm: Double,
    @ColumnInfo(name = "wind_speed_kmh")
    val windSpeedKmh: Double,
    @ColumnInfo(name = "wind_gusts_kmh")
    val windGustsKmh: Double,
    @ColumnInfo(name = "forecast_json")
    val forecastJson: String
)
