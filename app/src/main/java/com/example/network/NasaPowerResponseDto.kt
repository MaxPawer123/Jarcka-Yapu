package com.example.network

import com.squareup.moshi.Json

data class NasaPowerResponseDto(
    @Json(name = "type") val type: String? = null,
    @Json(name = "geometry") val geometry: NasaPowerGeometryDto? = null,
    @Json(name = "properties") val properties: NasaPowerPropertiesDto? = null,
    @Json(name = "header") val header: NasaPowerHeaderDto? = null,
    @Json(name = "messages") val messages: List<String>? = null,
    @Json(name = "parameters") val parameters: Map<String, NasaPowerParameterMetaDto>? = null
)

data class NasaPowerGeometryDto(
    @Json(name = "type") val type: String? = null,
    @Json(name = "coordinates") val coordinates: List<Double>? = null
)

data class NasaPowerPropertiesDto(
    @Json(name = "parameter") val parameter: Map<String, Map<String, Double?>>? = null
)

data class NasaPowerHeaderDto(
    @Json(name = "title") val title: String? = null,
    @Json(name = "api") val api: NasaPowerApiVersionDto? = null,
    @Json(name = "fill_value") val fillValue: Double? = null,
    @Json(name = "start") val start: String? = null,
    @Json(name = "end") val end: String? = null,
    @Json(name = "time_standard") val timeStandard: String? = null,
    @Json(name = "sources") val sources: List<String>? = null
)

data class NasaPowerApiVersionDto(
    @Json(name = "version") val version: String? = null,
    @Json(name = "name") val name: String? = null
)

data class NasaPowerParameterMetaDto(
    @Json(name = "units") val units: String? = null,
    @Json(name = "longname") val longname: String? = null
)

data class NasaPowerErrorDto(
    @Json(name = "message") val message: String? = null,
    @Json(name = "messages") val messages: List<String>? = null,
    @Json(name = "detail") val detail: String? = null
)
