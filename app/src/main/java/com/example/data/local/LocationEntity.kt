package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.model.AgriculturalLocation
import com.example.model.CoordinateSource
import com.example.model.RuralCommunity

@Entity(
    tableName = "agricultural_locations",
    indices = [
        Index(value = ["municipality_id"]),
        Index(value = ["is_active"]),
        Index(value = ["is_favorite"])
    ]
)
data class AgriculturalLocationEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "department_id")
    val departmentId: String,
    @ColumnInfo(name = "department_name")
    val departmentName: String,
    @ColumnInfo(name = "province_id")
    val provinceId: String,
    @ColumnInfo(name = "province_name")
    val provinceName: String,
    @ColumnInfo(name = "municipality_id")
    val municipalityId: String,
    @ColumnInfo(name = "municipality_name")
    val municipalityName: String,
    @ColumnInfo(name = "community_id")
    val communityId: String? = null,
    @ColumnInfo(name = "community_name")
    val communityName: String,
    @ColumnInfo(name = "parcela_name")
    val parcelaName: String,
    @ColumnInfo(name = "latitude")
    val latitude: Double,
    @ColumnInfo(name = "longitude")
    val longitude: Double,
    @ColumnInfo(name = "altitude_meters")
    val altitudeMeters: Int? = null,
    @ColumnInfo(name = "coordinate_source")
    val coordinateSource: String,
    @ColumnInfo(name = "ecological_region")
    val ecologicalRegion: String? = null,
    @ColumnInfo(name = "is_favorite")
    val isFavorite: Boolean = false,
    @ColumnInfo(name = "is_active")
    val isActive: Boolean = false,
    @ColumnInfo(name = "updated_at_millis")
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "custom_communities",
    indices = [
        Index(value = ["municipality_id"])
    ]
)
data class CustomCommunityEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "municipality_id")
    val municipalityId: String,
    @ColumnInfo(name = "province_id")
    val provinceId: String,
    @ColumnInfo(name = "department_id")
    val departmentId: String,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "latitude")
    val latitude: Double? = null,
    @ColumnInfo(name = "longitude")
    val longitude: Double? = null,
    @ColumnInfo(name = "altitude_meters")
    val altitudeMeters: Int? = null,
    @ColumnInfo(name = "coordinate_source")
    val coordinateSource: String,
    @ColumnInfo(name = "created_at_millis")
    val createdAtMillis: Long = System.currentTimeMillis()
)

fun AgriculturalLocationEntity.toDomain(): AgriculturalLocation = AgriculturalLocation(
    id = id,
    departmentId = departmentId,
    departmentName = departmentName,
    provinceId = provinceId,
    provinceName = provinceName,
    municipalityId = municipalityId,
    municipalityName = municipalityName,
    communityName = communityName,
    parcelaName = parcelaName,
    latitude = latitude,
    longitude = longitude,
    altitudeMeters = altitudeMeters,
    coordinateSource = CoordinateSource.fromRaw(coordinateSource),
    ecologicalRegion = ecologicalRegion,
    communityId = communityId,
    isFavorite = isFavorite,
    isActive = isActive,
    updatedAtMillis = updatedAtMillis
)

fun AgriculturalLocation.toEntity(): AgriculturalLocationEntity = AgriculturalLocationEntity(
    id = id,
    departmentId = departmentId,
    departmentName = departmentName,
    provinceId = provinceId,
    provinceName = provinceName,
    municipalityId = municipalityId,
    municipalityName = municipalityName,
    communityId = communityId,
    communityName = communityName,
    parcelaName = parcelaName,
    latitude = latitude,
    longitude = longitude,
    altitudeMeters = altitudeMeters,
    coordinateSource = coordinateSource.name,
    ecologicalRegion = ecologicalRegion,
    isFavorite = isFavorite,
    isActive = isActive,
    updatedAtMillis = updatedAtMillis
)

fun CustomCommunityEntity.toDomain(): RuralCommunity = RuralCommunity(
    id = id,
    municipalityId = municipalityId,
    provinceId = provinceId,
    departmentId = departmentId,
    name = name,
    latitude = latitude,
    longitude = longitude,
    altitudeMeters = altitudeMeters,
    coordinateSource = CoordinateSource.fromRaw(coordinateSource),
    isCustomUserRegistered = true
)

fun RuralCommunity.toCustomEntity(): CustomCommunityEntity = CustomCommunityEntity(
    id = id,
    municipalityId = municipalityId,
    provinceId = provinceId,
    departmentId = departmentId,
    name = name,
    latitude = latitude,
    longitude = longitude,
    altitudeMeters = altitudeMeters,
    coordinateSource = coordinateSource.name
)
