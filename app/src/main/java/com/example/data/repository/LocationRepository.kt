package com.example.data.repository

import android.content.Context
import com.example.data.BoliviaLocations
import com.example.data.local.JarkaYapuDatabase
import com.example.data.local.LocationDao
import com.example.data.local.toCustomEntity
import com.example.data.local.toDomain
import com.example.data.local.toEntity
import com.example.location.DeviceLocationService
import com.example.model.AgriculturalLocation
import com.example.model.AutoLocationStatus
import com.example.model.BoliviaTerritorialCatalog
import com.example.model.CoordinateSource
import com.example.model.Department
import com.example.model.Municipality
import com.example.model.MunicipalityLocation
import com.example.model.Province
import com.example.model.RuralCommunity
import com.example.model.isWithinBoliviaBounds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

private const val LOCATION_PREFS_NAME = "jarka_yapu_prefs"
private const val KEY_ACTIVE_LOCATION_ID = "selected_active_location_id"
private const val KEY_LEGACY_MUNICIPALITY = "selected_municipality"
private const val KEY_LEGACY_DEPT_ID = "selected_bolivia_department"
private const val KEY_LEGACY_PROV_ID = "selected_bolivia_province"

class LocationRepository internal constructor(
    private val context: Context,
    private val locationDao: LocationDao
) {
    private val prefs = context.getSharedPreferences(LOCATION_PREFS_NAME, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val initMutex = Mutex()
    private var initializedFromDb = false

    private val deviceLocationService = DeviceLocationService(context.applicationContext)
    private val autoDetectMutex = Mutex()
    private var hasAttemptedStartupAutoDetect = false

    val catalog: BoliviaTerritorialCatalog by lazy { loadCatalogFromAssets() }

    private val _activeLocation = MutableStateFlow(buildInitialSnapshotFromPrefs())
    val activeLocation: StateFlow<AgriculturalLocation> = _activeLocation.asStateFlow()

    private val _autoLocationStatus = MutableStateFlow<AutoLocationStatus>(AutoLocationStatus.Idle)
    val autoLocationStatus: StateFlow<AutoLocationStatus> = _autoLocationStatus.asStateFlow()

    val savedLocations: Flow<List<AgriculturalLocation>> = locationDao.observeAllLocations()
        .map { entities -> entities.map { it.toDomain() } }

    init {
        scope.launch {
            try {
                ensureInitialized()
                locationDao.observeActiveLocation().collect { entity ->
                    if (entity != null) {
                        val domain = entity.toDomain()
                        if (domain.updatedAtMillis >= _activeLocation.value.updatedAtMillis) {
                            _activeLocation.value = domain
                            persistLocationPrefs(domain)
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: IllegalStateException) {
                // Database was closed during teardown (e.g., short-lived Robolectric test DB)
            }
        }
    }

    internal fun shutdownForTest() {
        scope.cancel()
    }

    suspend fun ensureInitialized(): AgriculturalLocation = initMutex.withLock {
        if (!initializedFromDb) {
            val existing = withContext(Dispatchers.IO) { locationDao.getActiveLocation() }
            if (existing != null) {
                val domain = existing.toDomain()
                _activeLocation.value = domain
                persistLocationPrefs(domain)
            } else {
                val initial = buildInitialSnapshotFromPrefs()
                withContext(Dispatchers.IO) {
                    locationDao.saveAndSetActive(initial.toEntity())
                }
                _activeLocation.value = initial
                persistLocationPrefs(initial)
            }
            initializedFromDb = true
        }
        _activeLocation.value
    }

    fun hasLocationPermission(): Boolean = deviceLocationService.hasLocationPermission()

    fun markAutoLocationPermissionDenied() {
        _autoLocationStatus.value = AutoLocationStatus.PermissionNeeded
    }

    fun resolveCoordinatesToBolivianLocation(
        latitude: Double,
        longitude: Double,
        altitudeMeters: Int? = null
    ): AgriculturalLocation? {
        if (!isWithinBoliviaBounds(latitude, longitude)) return null
        val match = catalog.findNearestMatch(latitude, longitude) ?: return null
        val mun = match.municipality
        val prov = match.province
        val dept = match.department
        val comm = match.nearestCommunity
        return AgriculturalLocation(
            id = "loc_auto_gps_${mun.id}",
            departmentId = dept.id,
            departmentName = dept.name,
            provinceId = prov.id,
            provinceName = prov.name,
            municipalityId = mun.id,
            municipalityName = mun.name,
            communityName = comm?.name.orEmpty(),
            parcelaName = "Mi ubicación actual (${mun.name})",
            latitude = latitude,
            longitude = longitude,
            altitudeMeters = altitudeMeters ?: comm?.altitudeMeters ?: mun.altitudeMeters ?: prov.defaultAltitudeMeters,
            coordinateSource = CoordinateSource.GPS_DEVICE,
            ecologicalRegion = mun.ecologicalRegion ?: prov.ecologicalRegion,
            communityId = comm?.id,
            isFavorite = false,
            isActive = true,
            updatedAtMillis = System.currentTimeMillis()
        )
    }

    suspend fun tryAutoDetectDeviceLocation(forceRefresh: Boolean = false): AutoLocationStatus =
        autoDetectMutex.withLock {
            ensureInitialized()
            if (!forceRefresh && hasAttemptedStartupAutoDetect) {
                return@withLock _autoLocationStatus.value
            }
            hasAttemptedStartupAutoDetect = true

            if (!deviceLocationService.hasLocationPermission()) {
                val status = AutoLocationStatus.PermissionNeeded
                _autoLocationStatus.value = status
                return@withLock status
            }

            _autoLocationStatus.value = AutoLocationStatus.Detecting
            val coords = deviceLocationService.getCurrentCoordinates()
            if (coords == null) {
                val status = AutoLocationStatus.UnavailableFallback(
                    "Sin señal GPS reciente; usando última ubicación guardada."
                )
                _autoLocationStatus.value = status
                return@withLock status
            }

            if (!isWithinBoliviaBounds(coords.latitude, coords.longitude)) {
                val status = AutoLocationStatus.OutsideBolivia(coords.latitude, coords.longitude)
                _autoLocationStatus.value = status
                return@withLock status
            }

            val resolved = resolveCoordinatesToBolivianLocation(
                latitude = coords.latitude,
                longitude = coords.longitude,
                altitudeMeters = coords.altitudeMeters
            )
            if (resolved == null) {
                val status = AutoLocationStatus.UnavailableFallback(
                    "No se pudo asociar la coordenada a un municipio de Bolivia."
                )
                _autoLocationStatus.value = status
                return@withLock status
            }

            val saved = saveAndActivateLocation(resolved)
            val matchDist = catalog.findNearestMatch(coords.latitude, coords.longitude)?.distanceKm ?: 0.0
            val status = AutoLocationStatus.SyncedGps(
                label = "${saved.municipalityName}, ${saved.departmentName}",
                distanceKm = matchDist
            )
            _autoLocationStatus.value = status
            status
        }

    fun observeCommunities(municipalityId: String, query: String = ""): Flow<List<RuralCommunity>> {
        val catalogList = catalog.communitiesByMunicipality[municipalityId].orEmpty()
        return locationDao.observeCustomCommunities(municipalityId).map { customEntities ->
            val merged = (catalogList + customEntities.map { it.toDomain() })
                .distinctBy { it.id }
            val trimmed = query.trim().lowercase(Locale.ROOT)
            if (trimmed.isBlank()) {
                merged
            } else {
                merged.filter { it.name.lowercase(Locale.ROOT).contains(trimmed) }
            }
        }
    }

    suspend fun getCommunitiesSnapshot(municipalityId: String): List<RuralCommunity> =
        withContext(Dispatchers.IO) {
            val catalogList = catalog.communitiesByMunicipality[municipalityId].orEmpty()
            val customList = locationDao.getCustomCommunities(municipalityId).map { it.toDomain() }
            (catalogList + customList).distinctBy { it.id }
        }

    suspend fun registerManualCommunity(
        municipality: MunicipalityLocation,
        communityName: String,
        latitude: Double? = null,
        longitude: Double? = null,
        altitudeMeters: Int? = null,
        coordinateSource: CoordinateSource = CoordinateSource.MANUAL_INPUT
    ): RuralCommunity = withContext(Dispatchers.IO) {
        val cleanName = communityName.trim()
        require(cleanName.isNotBlank()) { "El nombre de la comunidad es obligatorio." }

        val slug = cleanName.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(24)
            .ifBlank { "com" }
        val community = RuralCommunity(
            id = "custom_${municipality.id}_${slug}_${System.currentTimeMillis() % 10000}",
            municipalityId = municipality.id,
            provinceId = municipality.provinceId,
            departmentId = municipality.departmentId,
            name = cleanName,
            latitude = latitude,
            longitude = longitude,
            altitudeMeters = altitudeMeters ?: municipality.altitudeMeters,
            coordinateSource = if (latitude != null && longitude != null) {
                coordinateSource
            } else {
                CoordinateSource.MANUAL_INPUT
            },
            isCustomUserRegistered = true
        )
        locationDao.upsertCustomCommunity(community.toCustomEntity())
        community
    }

    suspend fun saveAndActivateLocation(location: AgriculturalLocation): AgriculturalLocation =
        withContext(Dispatchers.IO) {
            ensureInitialized()
            val monotonicTime = maxOf(
                System.currentTimeMillis(),
                _activeLocation.value.updatedAtMillis + 1L
            )
            val normalized = location.copy(
                id = location.id.ifBlank { "loc_${UUID.randomUUID()}" },
                parcelaName = location.parcelaName.trim().ifBlank { "Parcela ${location.municipalityName}" },
                communityName = location.communityName.trim(),
                isActive = true,
                updatedAtMillis = monotonicTime
            )
            locationDao.saveAndSetActive(normalized.toEntity())
            _activeLocation.value = normalized
            persistLocationPrefs(normalized)
            normalized
        }

    suspend fun activateLocation(locationId: String): AgriculturalLocation? =
        withContext(Dispatchers.IO) {
            ensureInitialized()
            locationDao.activateExistingLocation(locationId)
            val updated = locationDao.getLocationById(locationId)?.toDomain() ?: return@withContext null
            _activeLocation.value = updated
            persistLocationPrefs(updated)
            updated
        }

    suspend fun toggleFavorite(locationId: String, isFavorite: Boolean) =
        withContext(Dispatchers.IO) {
            locationDao.updateFavorite(locationId, isFavorite)
            if (_activeLocation.value.id == locationId) {
                _activeLocation.value = _activeLocation.value.copy(isFavorite = isFavorite)
            }
        }

    suspend fun deleteSavedLocation(locationId: String) = withContext(Dispatchers.IO) {
        val wasActive = _activeLocation.value.id == locationId
        locationDao.deleteLocationById(locationId)
        if (wasActive) {
            val remaining = locationDao.getAllLocations().firstOrNull()
            if (remaining != null) {
                locationDao.activateExistingLocation(remaining.id)
                val activated = locationDao.getLocationById(remaining.id)?.toDomain() ?: buildDefaultLocation()
                _activeLocation.value = activated
                persistLocationPrefs(activated)
            } else {
                val fallback = buildDefaultLocation()
                locationDao.saveAndSetActive(fallback.toEntity())
                _activeLocation.value = fallback
                persistLocationPrefs(fallback)
            }
        }
    }

    suspend fun syncFromDepartmentProvince(departmentId: String, provinceId: String) {
        withContext(Dispatchers.IO) {
            ensureInitialized()
            val current = _activeLocation.value
            if (current.departmentId == departmentId && current.provinceId == provinceId) {
                return@withContext
            }
            val dept = catalog.findDepartment(departmentId) ?: return@withContext
            val prov = catalog.provincesByDepartment[dept.id]
                ?.firstOrNull { it.id == provinceId }
                ?: catalog.provincesByDepartment[dept.id]?.firstOrNull()
                ?: return@withContext
            val mun = catalog.municipalitiesByProvince[prov.id]?.firstOrNull()
                ?: return@withContext
            val firstComm = catalog.communitiesByMunicipality[mun.id]?.firstOrNull()

            val nextLocation = AgriculturalLocation(
                id = "loc_quick_${mun.id}",
                departmentId = dept.id,
                departmentName = dept.name,
                provinceId = prov.id,
                provinceName = prov.name,
                municipalityId = mun.id,
                municipalityName = mun.name,
                communityName = firstComm?.name.orEmpty(),
                parcelaName = "Parcela ${mun.name}",
                latitude = firstComm?.latitude ?: mun.latitude,
                longitude = firstComm?.longitude ?: mun.longitude,
                altitudeMeters = firstComm?.altitudeMeters ?: mun.altitudeMeters ?: prov.defaultAltitudeMeters,
                coordinateSource = CoordinateSource.CATALOG_MUNICIPAL,
                ecologicalRegion = mun.ecologicalRegion ?: prov.ecologicalRegion,
                communityId = firstComm?.id,
                isFavorite = false,
                isActive = true,
                updatedAtMillis = System.currentTimeMillis()
            )
            saveAndActivateLocation(nextLocation)
        }
    }

    suspend fun syncFromLegacyMunicipality(municipality: Municipality) {
        withContext(Dispatchers.IO) {
            ensureInitialized()
            val targetId = when (municipality) {
                Municipality.SICA_SICA -> "mun_lp_aroma_sica_sica"
                Municipality.PATACAMAYA -> "mun_lp_aroma_patacamaya"
                Municipality.AYO_AYO -> "mun_lp_aroma_ayo_ayo"
                Municipality.UMALA -> "mun_lp_aroma_umala"
            }
            val mun = catalog.findMunicipality(targetId) ?: return@withContext
            val prov = catalog.findProvince(mun.provinceId) ?: return@withContext
            val dept = catalog.findDepartment(mun.departmentId) ?: return@withContext
            val firstComm = catalog.communitiesByMunicipality[mun.id]?.firstOrNull()

            val nextLocation = AgriculturalLocation(
                id = "loc_quick_${mun.id}",
                departmentId = dept.id,
                departmentName = dept.name,
                provinceId = prov.id,
                provinceName = prov.name,
                municipalityId = mun.id,
                municipalityName = mun.name,
                communityName = firstComm?.name.orEmpty(),
                parcelaName = "Parcela ${mun.name}",
                latitude = mun.latitude,
                longitude = mun.longitude,
                altitudeMeters = mun.altitudeMeters,
                coordinateSource = CoordinateSource.CATALOG_MUNICIPAL,
                ecologicalRegion = mun.ecologicalRegion ?: prov.ecologicalRegion,
                communityId = firstComm?.id,
                isFavorite = false,
                isActive = true,
                updatedAtMillis = System.currentTimeMillis()
            )
            saveAndActivateLocation(nextLocation)
        }
    }

    fun buildDefaultLocation(): AgriculturalLocation {
        val deptId = BoliviaLocations.DEFAULT_DEPARTMENT_ID
        val provId = BoliviaLocations.DEFAULT_PROVINCE_ID
        val dept = catalog.findDepartment(deptId) ?: catalog.departments.first()
        val prov = catalog.provincesByDepartment[dept.id]?.firstOrNull { it.id == provId }
            ?: catalog.provincesByDepartment[dept.id]?.first()!!
        val mun = catalog.municipalitiesByProvince[prov.id]?.firstOrNull {
            it.id == "mun_lp_aroma_sica_sica"
        } ?: catalog.municipalitiesByProvince[prov.id]?.first()!!
        val firstComm = catalog.communitiesByMunicipality[mun.id]?.firstOrNull()

        return AgriculturalLocation(
            id = "loc_default_${mun.id}",
            departmentId = dept.id,
            departmentName = dept.name,
            provinceId = prov.id,
            provinceName = prov.name,
            municipalityId = mun.id,
            municipalityName = mun.name,
            communityName = firstComm?.name.orEmpty(),
            parcelaName = "Parcela ${mun.name}",
            latitude = firstComm?.latitude ?: mun.latitude,
            longitude = firstComm?.longitude ?: mun.longitude,
            altitudeMeters = mun.altitudeMeters ?: prov.defaultAltitudeMeters,
            coordinateSource = CoordinateSource.CATALOG_MUNICIPAL,
            ecologicalRegion = mun.ecologicalRegion ?: prov.ecologicalRegion,
            communityId = firstComm?.id,
            isFavorite = true,
            isActive = true
        )
    }

    private fun buildInitialSnapshotFromPrefs(): AgriculturalLocation {
        val savedDeptId = prefs.getString(KEY_LEGACY_DEPT_ID, BoliviaLocations.DEFAULT_DEPARTMENT_ID)
        val savedProvId = prefs.getString(KEY_LEGACY_PROV_ID, BoliviaLocations.DEFAULT_PROVINCE_ID)
        val legacyMuniRaw = prefs.getString(KEY_LEGACY_MUNICIPALITY, Municipality.SICA_SICA.name)
        val legacyMuni = runCatching {
            Municipality.valueOf(legacyMuniRaw ?: Municipality.SICA_SICA.name)
        }.getOrDefault(Municipality.SICA_SICA)

        val dept = catalog.findDepartment(savedDeptId) ?: return buildDefaultLocation()
        val prov = catalog.provincesByDepartment[dept.id]?.firstOrNull { it.id == savedProvId }
            ?: catalog.provincesByDepartment[dept.id]?.firstOrNull()
            ?: return buildDefaultLocation()

        val municipalities = catalog.municipalitiesByProvince[prov.id].orEmpty()
        val mun = if (prov.id == BoliviaLocations.DEFAULT_PROVINCE_ID) {
            municipalities.firstOrNull { it.legacyMunicipalityOrNull() == legacyMuni }
                ?: municipalities.firstOrNull()
        } else {
            municipalities.firstOrNull()
        } ?: return buildDefaultLocation()

        val firstComm = catalog.communitiesByMunicipality[mun.id]?.firstOrNull()
        val savedId = prefs.getString(KEY_ACTIVE_LOCATION_ID, null)
            ?.takeIf { it.isNotBlank() }
            ?: "loc_default_${mun.id}"

        return AgriculturalLocation(
            id = savedId,
            departmentId = dept.id,
            departmentName = dept.name,
            provinceId = prov.id,
            provinceName = prov.name,
            municipalityId = mun.id,
            municipalityName = mun.name,
            communityName = firstComm?.name.orEmpty(),
            parcelaName = "Parcela ${mun.name}",
            latitude = firstComm?.latitude ?: mun.latitude,
            longitude = firstComm?.longitude ?: mun.longitude,
            altitudeMeters = mun.altitudeMeters ?: prov.defaultAltitudeMeters,
            coordinateSource = CoordinateSource.CATALOG_MUNICIPAL,
            ecologicalRegion = mun.ecologicalRegion ?: prov.ecologicalRegion,
            communityId = firstComm?.id,
            isFavorite = true,
            isActive = true
        )
    }

    private fun persistLocationPrefs(location: AgriculturalLocation) {
        val editor = prefs.edit()
            .putString(KEY_ACTIVE_LOCATION_ID, location.id)
            .putString(KEY_LEGACY_DEPT_ID, location.departmentId)
            .putString(KEY_LEGACY_PROV_ID, location.provinceId)
        location.legacyMunicipalityOrNull()?.let { legacy ->
            editor.putString(KEY_LEGACY_MUNICIPALITY, legacy.name)
        }
        editor.apply()
    }

    private fun loadCatalogFromAssets(): BoliviaTerritorialCatalog {
        val jsonText = context.assets.open("bolivia_locations.json").bufferedReader().use { it.readText() }
        val root = JSONObject(jsonText)
        val deptArray = root.getJSONArray("departments")

        val departments = mutableListOf<Department>()
        val provincesByDept = mutableMapOf<String, List<Province>>()
        val municipalitiesByProv = mutableMapOf<String, List<MunicipalityLocation>>()
        val communitiesByMun = mutableMapOf<String, List<RuralCommunity>>()

        for (dIdx in 0 until deptArray.length()) {
            val dObj = deptArray.getJSONObject(dIdx)
            val deptId = dObj.getString("id")
            val department = Department(
                id = deptId,
                name = dObj.getString("name"),
                code = dObj.optString("code", ""),
                capitalName = dObj.optString("capitalName", "")
            )
            departments.add(department)

            val provArray = dObj.getJSONArray("provinces")
            val deptProvinces = mutableListOf<Province>()
            for (pIdx in 0 until provArray.length()) {
                val pObj = provArray.getJSONObject(pIdx)
                val provId = pObj.getString("id")
                val province = Province(
                    id = provId,
                    departmentId = deptId,
                    name = pObj.getString("name"),
                    capitalName = pObj.optString("capitalName", ""),
                    ecologicalRegion = pObj.optString("ecologicalRegion", "Altiplano"),
                    defaultLatitude = pObj.getDouble("defaultLatitude"),
                    defaultLongitude = pObj.getDouble("defaultLongitude"),
                    defaultAltitudeMeters = pObj.optIntOrNull("defaultAltitudeMeters")
                )
                deptProvinces.add(province)

                val munArray = pObj.getJSONArray("municipalities")
                val provMunicipalities = mutableListOf<MunicipalityLocation>()
                for (mIdx in 0 until munArray.length()) {
                    val mObj = munArray.getJSONObject(mIdx)
                    val munId = mObj.getString("id")
                    val municipality = MunicipalityLocation(
                        id = munId,
                        provinceId = provId,
                        departmentId = deptId,
                        name = mObj.getString("name"),
                        legacyMunicipalityCode = mObj.optStringOrNull("legacyMunicipalityCode"),
                        latitude = mObj.getDouble("latitude"),
                        longitude = mObj.getDouble("longitude"),
                        altitudeMeters = mObj.optIntOrNull("altitudeMeters") ?: province.defaultAltitudeMeters,
                        ecologicalRegion = mObj.optStringOrNull("ecologicalRegion") ?: province.ecologicalRegion
                    )
                    provMunicipalities.add(municipality)

                    val commArray = mObj.optJSONArray("communities")
                    val munCommunities = mutableListOf<RuralCommunity>()
                    if (commArray != null) {
                        for (cIdx in 0 until commArray.length()) {
                            val cObj = commArray.getJSONObject(cIdx)
                            munCommunities.add(
                                RuralCommunity(
                                    id = cObj.getString("id"),
                                    municipalityId = munId,
                                    provinceId = provId,
                                    departmentId = deptId,
                                    name = cObj.getString("name"),
                                    latitude = cObj.optDoubleOrNull("latitude"),
                                    longitude = cObj.optDoubleOrNull("longitude"),
                                    altitudeMeters = cObj.optIntOrNull("altitudeMeters"),
                                    coordinateSource = CoordinateSource.fromRaw(
                                        cObj.optStringOrNull("coordinateSource")
                                    ),
                                    isCustomUserRegistered = false
                                )
                            )
                        }
                    }
                    communitiesByMun[munId] = munCommunities
                }
                municipalitiesByProv[provId] = provMunicipalities
            }
            provincesByDept[deptId] = deptProvinces
        }

        return BoliviaTerritorialCatalog(
            departments = departments,
            provincesByDepartment = provincesByDept,
            municipalitiesByProvince = municipalitiesByProv,
            communitiesByMunicipality = communitiesByMun
        )
    }

    companion object {
        @Volatile
        private var INSTANCE: LocationRepository? = null

        fun getInstance(context: Context): LocationRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: LocationRepository(
                    context = context.applicationContext,
                    locationDao = JarkaYapuDatabase.getInstance(context).locationDao()
                ).also { INSTANCE = it }
            }
        }
    }
}

private fun JSONObject.optStringOrNull(key: String): String? =
    if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }

private fun JSONObject.optDoubleOrNull(key: String): Double? =
    if (isNull(key)) null else optDouble(key).takeIf { !it.isNaN() }

private fun JSONObject.optIntOrNull(key: String): Int? =
    if (isNull(key)) null else optInt(key)
