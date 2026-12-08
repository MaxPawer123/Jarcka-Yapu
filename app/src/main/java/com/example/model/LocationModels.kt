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

    fun findNearestMatch(latitude: Double, longitude: Double): TerritorialMatchResult? {
        if (allMunicipalities.isEmpty()) return null
        val nearestMun = allMunicipalities.minByOrNull { mun ->
            haversineDistanceKm(latitude, longitude, mun.latitude, mun.longitude)
        } ?: return null
        val distanceKm = haversineDistanceKm(latitude, longitude, nearestMun.latitude, nearestMun.longitude)
        val prov = findProvince(nearestMun.provinceId) ?: return null
        val dept = findDepartment(nearestMun.departmentId) ?: return null
        val communities = communitiesByMunicipality[nearestMun.id].orEmpty()
        val nearestCommunity = communities
            .filter { it.latitude != null && it.longitude != null }
            .map { comm ->
                comm to haversineDistanceKm(latitude, longitude, comm.latitude!!, comm.longitude!!)
            }
            .filter { (_, dist) -> dist <= 25.0 }
            .minByOrNull { it.second }
            ?.first

        return TerritorialMatchResult(
            department = dept,
            province = prov,
            municipality = nearestMun,
            nearestCommunity = nearestCommunity,
            distanceKm = distanceKm
        )
    }
}

data class TerritorialMatchResult(
    val department: Department,
    val province: Province,
    val municipality: MunicipalityLocation,
    val nearestCommunity: RuralCommunity?,
    val distanceKm: Double
)

data class ExploreLocationSelection(
    val selectedDepartment: Department,
    val availableProvinces: List<Province>,
    val selectedProvince: Province,
    val availableMunicipalities: List<MunicipalityLocation>,
    val selectedMunicipality: MunicipalityLocation
) {
    fun toAgriculturalLocation(): AgriculturalLocation = AgriculturalLocation(
        id = "explore_${selectedMunicipality.id}",
        departmentId = selectedDepartment.id,
        departmentName = selectedDepartment.name,
        provinceId = selectedProvince.id,
        provinceName = selectedProvince.name,
        municipalityId = selectedMunicipality.id,
        municipalityName = selectedMunicipality.name,
        communityName = "",
        parcelaName = "Consulta manual · ${selectedMunicipality.name}",
        latitude = selectedMunicipality.latitude,
        longitude = selectedMunicipality.longitude,
        altitudeMeters = selectedMunicipality.altitudeMeters ?: selectedProvince.defaultAltitudeMeters,
        coordinateSource = CoordinateSource.CATALOG_MUNICIPAL,
        ecologicalRegion = selectedMunicipality.ecologicalRegion ?: selectedProvince.ecologicalRegion,
        communityId = null,
        isFavorite = false,
        isActive = false
    )

    companion object {
        fun initial(catalog: BoliviaTerritorialCatalog, defaultDeptId: String = "cochabamba"): ExploreLocationSelection {
            val dept = catalog.findDepartment(defaultDeptId)
                ?: catalog.departments.first()
            val provinces = catalog.provincesByDepartment[dept.id].orEmpty()
            val prov = provinces.first()
            val municipalities = catalog.municipalitiesByProvince[prov.id].orEmpty()
            val mun = municipalities.first()
            return ExploreLocationSelection(
                selectedDepartment = dept,
                availableProvinces = provinces,
                selectedProvince = prov,
                availableMunicipalities = municipalities,
                selectedMunicipality = mun
            )
        }
    }
}

sealed interface AutoLocationStatus {
    data object Idle : AutoLocationStatus
    data object Detecting : AutoLocationStatus
    data class SyncedGps(val label: String, val distanceKm: Double) : AutoLocationStatus
    data class OutsideBolivia(val latitude: Double, val longitude: Double) : AutoLocationStatus
    data object PermissionNeeded : AutoLocationStatus
    data class UnavailableFallback(val reason: String) : AutoLocationStatus
}

fun isWithinBoliviaBounds(latitude: Double, longitude: Double): Boolean {
    return latitude in -23.1..-9.4 && longitude in -70.0..-57.2
}

fun haversineDistanceKm(
    lat1: Double,
    lon1: Double,
    lat2: Double,
    lon2: Double
): Double {
    val earthRadiusKm = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val radLat1 = Math.toRadians(lat1)
    val radLat2 = Math.toRadians(lat2)
    val a = kotlin.math.sin(dLat / 2.0) * kotlin.math.sin(dLat / 2.0) +
        kotlin.math.cos(radLat1) * kotlin.math.cos(radLat2) *
        kotlin.math.sin(dLon / 2.0) * kotlin.math.sin(dLon / 2.0)
    val c = 2.0 * kotlin.math.atan2(kotlin.math.sqrt(a), kotlin.math.sqrt(1.0 - a))
    return earthRadiusKm * c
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
