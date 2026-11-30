package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.BoliviaLocations
import com.example.data.DepartamentoBolivia
import com.example.data.LocalAgronomyDataset
import com.example.data.ProvinciaBolivia
import com.example.data.local.CostEntryDao
import com.example.data.local.SavedDiagnosisDao
import com.example.data.local.SoilReportDao
import com.example.data.local.WeatherReportDao
import com.example.model.AgriculturalLocation
import com.example.model.BoliviaTelemetryUiState
import com.example.model.ChemicalTreatment
import com.example.model.ConnectivityMode
import com.example.model.CostEntryEntity
import com.example.model.CropType
import com.example.model.DiagnosisResult
import com.example.model.Municipality
import com.example.model.OrganicTreatment
import com.example.model.ProblemCategory
import com.example.model.SavedDiagnosisEntity
import com.example.model.SoilReport
import com.example.model.UrgencyLevel
import com.example.model.WeatherReport
import com.example.network.ClimaBoliviaService
import com.example.network.NasaSueloService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

private const val PREFS_NAME = "jarka_yapu_prefs"
private const val KEY_CONNECTIVITY_MODE = "connectivity_mode"
private const val KEY_MUNICIPALITY = "selected_municipality"
private const val KEY_BOLIVIA_DEPARTMENT_ID = "selected_bolivia_department"
private const val KEY_BOLIVIA_PROVINCE_ID = "selected_bolivia_province"
private const val KEY_CREATOR_CREDIT = "creator_credit"
private const val KEY_CUSTOM_LOGO_PATH = "custom_logo_path"
private const val SEP = "||"

class JarkaYapuRepository(
    private val context: Context,
    private val savedDiagnosisDao: SavedDiagnosisDao,
    private val costEntryDao: CostEntryDao,
    private val weatherReportDao: WeatherReportDao,
    private val soilReportDao: SoilReportDao,
    private val climaBoliviaService: ClimaBoliviaService = ClimaBoliviaService(),
    private val nasaSueloService: NasaSueloService = NasaSueloService()
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val weatherMemoryCache = ConcurrentHashMap<String, WeatherReport>()
    private val soilMemoryCache = ConcurrentHashMap<String, SoilReport>()

    val savedDiagnoses: Flow<List<SavedDiagnosisEntity>> = savedDiagnosisDao.observeAll()
    val costEntries: Flow<List<CostEntryEntity>> = costEntryDao.observeAll()
    val totalCostBs: Flow<Double> = costEntryDao.observeTotalCostBs()

    fun getInitialConnectivityMode(): ConnectivityMode {
        val raw = prefs.getString(KEY_CONNECTIVITY_MODE, ConnectivityMode.OFFLINE_CAMPO.name)
        return runCatching { ConnectivityMode.valueOf(raw ?: ConnectivityMode.OFFLINE_CAMPO.name) }
            .getOrDefault(ConnectivityMode.OFFLINE_CAMPO)
    }

    fun saveConnectivityMode(mode: ConnectivityMode) {
        prefs.edit().putString(KEY_CONNECTIVITY_MODE, mode.name).apply()
    }

    fun getInitialMunicipality(): Municipality {
        val raw = prefs.getString(KEY_MUNICIPALITY, Municipality.SICA_SICA.name)
        return runCatching { Municipality.valueOf(raw ?: Municipality.SICA_SICA.name) }
            .getOrDefault(Municipality.SICA_SICA)
    }

    fun saveMunicipality(municipality: Municipality) {
        prefs.edit().putString(KEY_MUNICIPALITY, municipality.name).apply()
    }

    fun getInitialBoliviaDepartmentId(): String {
        val raw = prefs.getString(KEY_BOLIVIA_DEPARTMENT_ID, BoliviaLocations.DEFAULT_DEPARTMENT_ID)
        return BoliviaLocations.findDepartamento(raw).id
    }

    fun getInitialBoliviaProvinceId(): String {
        val raw = prefs.getString(KEY_BOLIVIA_PROVINCE_ID, BoliviaLocations.DEFAULT_PROVINCE_ID)
        return BoliviaLocations.findProvincia(raw).id
    }

    fun saveBoliviaLocation(departmentId: String, provinceId: String) {
        prefs.edit()
            .putString(KEY_BOLIVIA_DEPARTMENT_ID, departmentId)
            .putString(KEY_BOLIVIA_PROVINCE_ID, provinceId)
            .apply()
    }

    fun observeWeatherReport(provinceId: String): Flow<WeatherReport?> =
        weatherReportDao.observeByProvince(provinceId)

    fun observeSoilReport(provinceId: String): Flow<SoilReport?> =
        soilReportDao.observeByProvince(provinceId)

    fun getMemoryCachedWeather(provinceId: String): WeatherReport? =
        weatherMemoryCache[provinceId]

    fun getMemoryCachedSoil(provinceId: String): SoilReport? =
        soilMemoryCache[provinceId]

    suspend fun warmUpTelemetryCache() = withContext(Dispatchers.IO) {
        weatherReportDao.getAll().forEach { report ->
            weatherMemoryCache[report.provinceId] = report
        }
        soilReportDao.getAll().forEach { report ->
            soilMemoryCache[report.provinceId] = report
        }
    }

    suspend fun getCachedWeatherReport(provinceId: String): WeatherReport? =
        weatherMemoryCache[provinceId] ?: weatherReportDao.getByProvince(provinceId)?.also {
            weatherMemoryCache[provinceId] = it
        }

    suspend fun getCachedSoilReport(provinceId: String): SoilReport? =
        soilMemoryCache[provinceId] ?: soilReportDao.getByProvince(provinceId)?.also {
            soilMemoryCache[provinceId] = it
        }

    suspend fun saveWeatherReport(report: WeatherReport) {
        weatherMemoryCache[report.provinceId] = report
        weatherReportDao.upsert(report)
    }

    suspend fun saveSoilReport(report: SoilReport) {
        soilMemoryCache[report.provinceId] = report
        soilReportDao.upsert(report)
    }

    /**
     * Flujo Cache-First (Stale-While-Revalidate):
     * 1. Emite de forma instantánea el dato guardado en caché (memoria L1 / Room L2).
     * 2. Si [shouldFetchRemote] es true, consulta Open-Meteo en segundo plano y actualiza Room + UI.
     */
    fun streamWeatherReport(
        departamento: DepartamentoBolivia,
        provincia: ProvinciaBolivia,
        shouldFetchRemote: Boolean,
        offlineNotice: String? = null
    ): Flow<BoliviaTelemetryUiState<WeatherReport>> = flow {
        val localCached = getCachedWeatherReport(provincia.id)

        if (!shouldFetchRemote) {
            val report = localCached ?: climaBoliviaService.buildOfflineFallbackReport(departamento, provincia)
                .also { saveWeatherReport(it) }
            emit(
                BoliviaTelemetryUiState.Success(
                    data = report,
                    sourceBadge = if (report.isOfflineFallback) {
                        "Respaldo ${provincia.pisoEcologico.displayName} · Room"
                    } else {
                        "Room Offline · Guardado"
                    },
                    networkWarning = offlineNotice,
                    isRefreshing = false
                )
            )
            return@flow
        }

        if (localCached != null) {
            emit(
                BoliviaTelemetryUiState.Success(
                    data = localCached,
                    sourceBadge = if (localCached.isOfflineFallback) {
                        "Respaldo ${provincia.pisoEcologico.displayName} · Caché"
                    } else {
                        "Room Caché · Guardado"
                    },
                    isRefreshing = true
                )
            )
        } else {
            emit(BoliviaTelemetryUiState.Loading)
        }

        try {
            val fresh = climaBoliviaService.fetchWeatherForProvince(departamento, provincia)
            saveWeatherReport(fresh)
            emit(
                BoliviaTelemetryUiState.Success(
                    data = fresh,
                    sourceBadge = "En vivo · Open-Meteo (Guardado en Room)",
                    isRefreshing = false
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val errorMsg = "No se pudo consultar Open-Meteo: ${e.localizedMessage ?: "error de red"}"
            if (localCached != null) {
                emit(
                    BoliviaTelemetryUiState.Success(
                        data = localCached,
                        sourceBadge = "Room Offline · Última lectura",
                        networkWarning = "$errorMsg. Mostrando caché local.",
                        isRefreshing = false
                    )
                )
            } else {
                emit(
                    BoliviaTelemetryUiState.Error(
                        message = errorMsg,
                        cachedFallback = climaBoliviaService.buildOfflineFallbackReport(departamento, provincia)
                    )
                )
            }
        }
    }.flowOn(Dispatchers.IO)

    /**
     * Flujo Cache-First (Stale-While-Revalidate) para NASA POWER:
     * 1. Emite de forma instantánea el dato de suelo guardado en caché (memoria L1 / Room L2).
     * 2. Si [shouldFetchRemote] es true, consulta NASA POWER en segundo plano y actualiza Room + UI.
     */
    fun streamSoilReport(
        departamento: DepartamentoBolivia,
        provincia: ProvinciaBolivia,
        shouldFetchRemote: Boolean,
        offlineNotice: String? = null
    ): Flow<BoliviaTelemetryUiState<SoilReport>> = flow {
        val localCached = getCachedSoilReport(provincia.id)

        if (!shouldFetchRemote) {
            val report = localCached ?: nasaSueloService.buildOfflineFallbackReport(departamento, provincia)
                .also { saveSoilReport(it) }
            emit(
                BoliviaTelemetryUiState.Success(
                    data = report,
                    sourceBadge = if (report.isOfflineFallback) {
                        "Respaldo ${provincia.pisoEcologico.displayName} · Room"
                    } else {
                        "Room Offline · Guardado"
                    },
                    networkWarning = offlineNotice,
                    isRefreshing = false
                )
            )
            return@flow
        }

        if (localCached != null) {
            emit(
                BoliviaTelemetryUiState.Success(
                    data = localCached,
                    sourceBadge = if (localCached.isOfflineFallback) {
                        "Respaldo ${provincia.pisoEcologico.displayName} · Caché"
                    } else {
                        "Room Caché · Guardado"
                    },
                    isRefreshing = true
                )
            )
        } else {
            emit(BoliviaTelemetryUiState.Loading)
        }

        try {
            val fresh = nasaSueloService.fetchSoilForProvince(departamento, provincia)
            saveSoilReport(fresh)
            emit(
                BoliviaTelemetryUiState.Success(
                    data = fresh,
                    sourceBadge = "En vivo · NASA POWER (Guardado en Room)",
                    isRefreshing = false
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val errorMsg = "No se pudo consultar NASA POWER: ${e.localizedMessage ?: "error de red"}"
            if (localCached != null) {
                emit(
                    BoliviaTelemetryUiState.Success(
                        data = localCached,
                        sourceBadge = "Room Offline · Última lectura",
                        networkWarning = "$errorMsg. Mostrando caché local.",
                        isRefreshing = false
                    )
                )
            } else {
                emit(
                    BoliviaTelemetryUiState.Error(
                        message = errorMsg,
                        cachedFallback = nasaSueloService.buildOfflineFallbackReport(departamento, provincia)
                    )
                )
            }
        }
    }.flowOn(Dispatchers.IO)

    fun getCreatorCredit(): String {
        return prefs.getString(KEY_CREATOR_CREDIT, "Jark'a Yapu · Provincia Aroma")
            ?.ifBlank { "Jark'a Yapu · Provincia Aroma" }
            ?: "Jark'a Yapu · Provincia Aroma"
    }

    fun saveCreatorCredit(credit: String) {
        prefs.edit().putString(KEY_CREATOR_CREDIT, credit.trim()).apply()
    }

    fun getCustomLogoPath(): String? {
        val path = prefs.getString(KEY_CUSTOM_LOGO_PATH, null) ?: return null
        return if (File(path).exists()) path else null
    }

    suspend fun saveCustomLogoFromUri(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val logosDir = File(context.filesDir, "logos").apply { mkdirs() }
            val destFile = File(logosDir, "custom_brand_logo.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            }
            if (destFile.exists() && destFile.length() > 0L) {
                prefs.edit().putString(KEY_CUSTOM_LOGO_PATH, destFile.absolutePath).apply()
                destFile.absolutePath
            } else {
                null
            }
        }.getOrNull()
    }

    fun clearCustomLogo() {
        val current = prefs.getString(KEY_CUSTOM_LOGO_PATH, null)
        if (!current.isNullOrBlank()) {
            runCatching { File(current).delete() }
        }
        prefs.edit().remove(KEY_CUSTOM_LOGO_PATH).apply()
    }

    suspend fun saveDiagnosisToParcela(
        result: DiagnosisResult,
        parcelaName: String,
        municipality: Municipality,
        crossClimateAlert: String,
        activeLocation: AgriculturalLocation? = null
    ): Long {
        val resolvedMunicipalityName = activeLocation?.municipalityName?.takeIf { it.isNotBlank() }
            ?: municipality.displayName
        val resolvedParcela = parcelaName.trim().ifBlank {
            activeLocation?.parcelaName?.takeIf { it.isNotBlank() } ?: "Parcela Principal"
        }
        val entity = SavedDiagnosisEntity(
            diagnosisCode = result.id,
            parcelaName = resolvedParcela,
            municipalityName = resolvedMunicipalityName,
            cropDisplayName = result.cropDisplayName,
            commonName = result.commonName,
            localName = result.localName,
            scientificName = result.scientificName,
            categoryName = result.category.name,
            urgencyName = result.urgency.name,
            harvestImpactAlert = result.harvestImpactAlert,
            symptomsJoined = result.keySymptoms.joinToString(SEP),
            organicName = result.organicTreatment.name,
            organicIngredientsJoined = result.organicTreatment.ingredients.joinToString(SEP),
            organicStepsJoined = result.organicTreatment.preparationSteps.joinToString(SEP),
            organicApplication = result.organicTreatment.applicationGuide,
            chemicalActive = result.chemicalTreatment.activeIngredient,
            chemicalDosage = result.chemicalTreatment.dosagePer20L,
            chemicalFrequency = result.chemicalTreatment.frequency,
            chemicalCarenciaDays = result.chemicalTreatment.preHarvestDays,
            chemicalSafety = result.chemicalTreatment.safetyNote,
            culturalJoined = result.culturalPrevention.joinToString(SEP),
            crossClimateAlert = crossClimateAlert,
            photoUri = result.capturedPhotoUri,
            referenceResKey = LocalAgronomyDataset.getReferenceResKey(result.cropType),
            isFromCloudAi = result.isFromCloudAi,
            locationId = activeLocation?.id,
            departmentName = activeLocation?.departmentName.orEmpty(),
            provinceName = activeLocation?.provinceName.orEmpty(),
            communityName = activeLocation?.communityName.orEmpty()
        )
        return savedDiagnosisDao.insert(entity)
    }

    suspend fun deleteSavedDiagnosis(id: Long) = savedDiagnosisDao.deleteById(id)

    suspend fun addCostEntry(
        parcelaName: String,
        cropName: String,
        diagnosisTitle: String,
        inputName: String,
        inputCostBs: Double,
        laborDays: Double,
        laborDailyRateBs: Double,
        notes: String
    ): Long {
        val total = inputCostBs + (laborDays * laborDailyRateBs)
        val entry = CostEntryEntity(
            parcelaName = parcelaName.ifBlank { "Parcela Principal" },
            cropName = cropName.ifBlank { "Cultivo General" },
            diagnosisTitle = diagnosisTitle,
            inputName = inputName.ifBlank { "Insumo de tratamiento" },
            inputCostBs = inputCostBs,
            laborDays = laborDays,
            laborDailyRateBs = laborDailyRateBs,
            totalCostBs = total,
            notes = notes.trim()
        )
        return costEntryDao.insert(entry)
    }

    suspend fun deleteCostEntry(id: Long) = costEntryDao.deleteById(id)

    fun mapEntityToDiagnosisResult(entity: SavedDiagnosisEntity): DiagnosisResult {
        val cropType = when {
            entity.cropDisplayName.contains("Quinua", ignoreCase = true) -> CropType.QUINUA
            entity.cropDisplayName.contains("Papa", ignoreCase = true) -> CropType.PAPA
            entity.cropDisplayName.contains("Zanahoria", ignoreCase = true) -> CropType.ZANAHORIA
            else -> CropType.OTRO
        }
        val category = runCatching { ProblemCategory.valueOf(entity.categoryName) }
            .getOrDefault(ProblemCategory.HONGO_ENFERMEDAD)
        val urgency = runCatching { UrgencyLevel.valueOf(entity.urgencyName) }
            .getOrDefault(UrgencyLevel.MEDIO)

        return DiagnosisResult(
            id = entity.diagnosisCode,
            cropType = cropType,
            cropDisplayName = entity.cropDisplayName,
            commonName = entity.commonName,
            localName = entity.localName,
            scientificName = entity.scientificName,
            category = category,
            referenceImageRes = LocalAgronomyDataset.findReferenceResByKey(entity.referenceResKey),
            capturedPhotoUri = entity.photoUri,
            keySymptoms = entity.symptomsJoined.split(SEP).filter { it.isNotBlank() },
            urgency = urgency,
            harvestImpactAlert = entity.harvestImpactAlert,
            organicTreatment = OrganicTreatment(
                name = entity.organicName,
                ingredients = entity.organicIngredientsJoined.split(SEP).filter { it.isNotBlank() },
                preparationSteps = entity.organicStepsJoined.split(SEP).filter { it.isNotBlank() },
                applicationGuide = entity.organicApplication
            ),
            chemicalTreatment = ChemicalTreatment(
                activeIngredient = entity.chemicalActive,
                dosagePer20L = entity.chemicalDosage,
                frequency = entity.chemicalFrequency,
                preHarvestDays = entity.chemicalCarenciaDays,
                safetyNote = entity.chemicalSafety
            ),
            culturalPrevention = entity.culturalJoined.split(SEP).filter { it.isNotBlank() },
            defaultCrossClimateAlert = entity.crossClimateAlert,
            isFromCloudAi = entity.isFromCloudAi
        )
    }
}
