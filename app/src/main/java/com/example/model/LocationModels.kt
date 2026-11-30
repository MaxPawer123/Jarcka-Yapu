package com.example.model

import java.util.Locale

enum class CoordinateSource(val displayLabel: String) {
    CATALOG_MUNICIPAL("Catálogo municipal INE"),
    CATALOG_COMMUNITY("Comunidad verificada"),
    GPS_DEVICE("GPS del dispositivo"),
    MANUAL_INPUT("Registro manual");

    companion object {
        fun fromRaw(raw: String?): CoordinateSource {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
                ?: CATALOG_MUNICIPAL
        }
    }
}

data class Department(
    val id: String,
    val name: String,
    val code: String,
    val capitalName: String = ""
)

data class Province(
    val id: String,
    val departmentId: String,
    val name: String,
    val capitalName: String = "",
    val ecologicalRegion: String = "Altiplano",
    val defaultLatitude: Double,
    val defaultLongitude: Double,
    val defaultAltitudeMeters: Int? = null
)

data class MunicipalityLocation(
    val id: String,
    val provinceId: String,
    val departmentId: String,
    val name: String,
    val legacyMunicipalityCode: String? = null,
    val latitude: Double,
    val longitude: Double,
    val altitudeMeters: Int? = null,
    val ecologicalRegion: String? = null
) {
    fun legacyMunicipalityOrNull(): Municipality? =
        resolveLegacyMunicipalityOrNull(id, name, legacyMunicipalityCode)
}

data class RuralCommunity(
    val id: String,
    val municipalityId: String,
    val provinceId: String,
    val departmentId: String,
    val name: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val altitudeMeters: Int? = null,
    val coordinateSource: CoordinateSource = CoordinateSource.CATALOG_MUNICIPAL,
    val isCustomUserRegistered: Boolean = false
)

data class AgriculturalLocation(
    val id: String,
    val departmentId: String,
    val departmentName: String,
    val provinceId: String,
    val provinceName: String,
    val municipalityId: String,
    val municipalityName: String,
    val communityName: String,
    val parcelaName: String,
    val latitude: Double,
    val longitude: Double,
    val altitudeMeters: Int? = null,
    val coordinateSource: CoordinateSource = CoordinateSource.CATALOG_MUNICIPAL,
    val ecologicalRegion: String? = null,
    val communityId: String? = null,
    val isFavorite: Boolean = false,
    val isActive: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val hasLocalAromaFicha: Boolean
        get() = legacyMunicipalityOrNull() != null

    fun legacyMunicipalityOrNull(): Municipality? =
        resolveLegacyMunicipalityOrNull(municipalityId, municipalityName, null)

    fun shortLabel(): String {
        val place = communityName.ifBlank { municipalityName }
        return "$place · $departmentName"
    }

    fun hierarchyLine(): String = buildList {
        if (departmentName.isNotBlank()) add(departmentName)
        if (provinceName.isNotBlank()) add("Prov. $provinceName")
        if (municipalityName.isNotBlank()) add(municipalityName)
        if (communityName.isNotBlank()) add(communityName)
    }.joinToString(" → ")

    fun formattedCoordinates(): String = String.format(
        Locale.US,
        "Lat %.4f°, Lon %.4f°%s",
        latitude,
        longitude,
        altitudeMeters?.let { " · $it m s.n.m." }.orEmpty()
    )
}

data class BoliviaTerritorialCatalog(
    val departments: List<Department>,
    val provincesByDepartment: Map<String, List<Province>>,
    val municipalitiesByProvince: Map<String, List<MunicipalityLocation>>,
    val communitiesByMunicipality: Map<String, List<RuralCommunity>>
) {
    val allProvinces: List<Province> by lazy {
        provincesByDepartment.values.flatten()
    }

    val allMunicipalities: List<MunicipalityLocation> by lazy {
        municipalitiesByProvince.values.flatten()
    }

    fun findDepartment(departmentId: String?): Department? =
        departments.firstOrNull { it.id == departmentId }

    fun findProvince(provinceId: String?): Province? =
        allProvinces.firstOrNull { it.id == provinceId }

    fun findMunicipality(municipalityId: String?): MunicipalityLocation? =
        allMunicipalities.firstOrNull { it.id == municipalityId }
}

/**
 * Resuelve únicamente los 4 municipios de Provincia Aroma que disponen de fichas
 * agronómicas locales offline en [com.example.data.LocalAgronomyDataset].
 * Devuelve `null` para cualquier otro municipio (como Calamarca, Colquencha, Collana u otros
 * departamentos) para evitar sustituir silenciosamente datos de Sica Sica.
 */
fun resolveLegacyMunicipalityOrNull(
    municipalityId: String?,
    municipalityName: String?,
    legacyCode: String? = null
): Municipality? {
    if (!legacyCode.isNullOrBlank()) {
        runCatching { Municipality.valueOf(legacyCode.trim()) }.getOrNull()?.let { return it }
    }
    return when (municipalityId?.trim()?.lowercase(Locale.ROOT)) {
        "mun_lp_aroma_sica_sica" -> Municipality.SICA_SICA
        "mun_lp_aroma_patacamaya" -> Municipality.PATACAMAYA
        "mun_lp_aroma_ayo_ayo" -> Municipality.AYO_AYO
        "mun_lp_aroma_umala" -> Municipality.UMALA
        else -> {
            val normalizedName = municipalityName?.trim()?.lowercase(Locale.ROOT) ?: return null
            when (normalizedName) {
                "sica sica", "villa aroma", "villa aroma (sica sica)" -> Municipality.SICA_SICA
                "patacamaya" -> Municipality.PATACAMAYA
                "ayo ayo" -> Municipality.AYO_AYO
                "umala" -> Municipality.UMALA
                else -> null
            }
        }
    }
}
