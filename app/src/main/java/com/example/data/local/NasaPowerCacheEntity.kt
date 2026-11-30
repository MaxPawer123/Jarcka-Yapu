package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "nasa_power_cache",
    indices = [
        Index(value = ["location_id"]),
        Index(value = ["fetched_at_millis"])
    ]
)
data class NasaPowerCacheEntity(
    @PrimaryKey
    @ColumnInfo(name = "cell_period_key")
    val cellPeriodKey: String,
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
    @ColumnInfo(name = "period_days")
    val periodDays: Int,
    @ColumnInfo(name = "fetched_at_millis")
    val fetchedAtMillis: Long,
    @ColumnInfo(name = "latest_observation_date_iso")
    val latestObservationDateIso: String,
    @ColumnInfo(name = "series_json")
    val seriesJson: String
)
