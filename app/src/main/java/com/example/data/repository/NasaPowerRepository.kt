package com.example.data.repository

import com.example.data.local.NasaPowerCacheDao
import com.example.data.local.NasaPowerCacheEntity
import com.example.domain.SoilConservationEngine
import com.example.model.AgriculturalLocation
import com.example.model.NasaPowerAgroSeries
import com.example.model.NasaPowerPeriod
import com.example.model.SoilConsultationContext
import com.example.model.SoilDiagnosisReport
import com.example.model.SoilUiState
import com.example.network.NasaPowerService
import com.example.network.OpenMeteoService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class NasaPowerRepository(
    private val nasaPowerCacheDao: NasaPowerCacheDao,
    private val nasaPowerService: NasaPowerService = NasaPowerService(),
    private val conservationEngine: SoilConservationEngine = SoilConservationEngine(),
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    private val seriesAdapter = OpenMeteoService.moshi.adapter(NasaPowerAgroSeries::class.java)
    private val networkScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlightMutex = Mutex()
    private val inFlightByKey = mutableMapOf<String, Deferred<NasaPowerAgroSeries>>()

    fun streamSoilSeriesForLocation(
        location: AgriculturalLocation,
        period: NasaPowerPeriod,
        consultationContext: SoilConsultationContext = SoilConsultationContext(),
        isOnline: Boolean = true,
        forceRefresh: Boolean = false
    ): Flow<SoilUiState> = flow {
        val cellPeriodKey = NasaPowerAgroSeries.buildCellPeriodKey(
            latitude = location.latitude,
            longitude = location.longitude,
            periodDays = period.days
        )
        val locationLabel = location.hierarchyLine()
        val now = clock()

        val cachedSeries = readCachedSeries(cellPeriodKey, location)
        if (cachedSeries != null) {
            val isStale = cachedSeries.isStale(now)
            val ageMinutes = cachedSeries.cacheAgeMinutes(now)
            val diagnosis = conservationEngine.evaluate(cachedSeries, location, consultationContext)

            if (!isOnline) {
                emit(
                    SoilUiState.Cached(
                        series = cachedSeries,
                        diagnosis = diagnosis,
                        cacheAgeMinutes = ageMinutes,
                        isStale = isStale,
                        isRefreshing = false
                    )
                )
                return@flow
            }

            // Evita consultas repetidas a la misma celda geográfica y período si el caché es vigente.
            if (!forceRefresh && !isStale) {
                emit(
                    SoilUiState.Cached(
                        series = cachedSeries,
                        diagnosis = diagnosis,
                        cacheAgeMinutes = ageMinutes,
                        isStale = false,
                        isRefreshing = false
                    )
                )
                return@flow
            }

            emit(
                SoilUiState.Cached(
                    series = cachedSeries,
                    diagnosis = diagnosis,
                    cacheAgeMinutes = ageMinutes,
                    isStale = isStale,
                    isRefreshing = true
                )
            )
        } else {
            if (!isOnline) {
                emit(
                    SoilUiState.Empty(
                        locationLabel = locationLabel,
                        periodLabel = period.label,
                        message = "Sin series históricas de NASA POWER guardadas para $locationLabel (${period.shortLabel}). Conéctate a internet para consultar los datos reales sin inventar valores.",
                        cellPeriodKey = cellPeriodKey
                    )
                )
                return@flow
            }
            emit(SoilUiState.Loading)
        }

        try {
            val freshSeries = fetchAndDeduplicate(location, period, cellPeriodKey)
            saveSeriesToCache(freshSeries)
            val diagnosis = conservationEngine.evaluate(freshSeries, location, consultationContext)
            emit(
                SoilUiState.Success(
                    series = freshSeries,
                    diagnosis = diagnosis,
                    cacheAgeMinutes = 0L,
                    isRefreshing = false
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val errorMsg = e.localizedMessage
                ?: "No se pudo consultar la serie histórica de NASA POWER."
            if (cachedSeries != null) {
                val nowAfterFail = clock()
                val diagnosis = conservationEngine.evaluate(cachedSeries, location, consultationContext)
                emit(
                    SoilUiState.Cached(
                        series = cachedSeries,
                        diagnosis = diagnosis,
                        cacheAgeMinutes = cachedSeries.cacheAgeMinutes(nowAfterFail),
                        isStale = cachedSeries.isStale(nowAfterFail),
                        isRefreshing = false,
                        refreshErrorMessage = errorMsg
                    )
                )
            } else {
                emit(
                    SoilUiState.Error(
                        message = errorMsg,
                        canRetry = true,
                        locationLabel = locationLabel,
                        periodLabel = period.label,
                        cellPeriodKey = cellPeriodKey
                    )
                )
            }
        }
    }

    fun evaluateDiagnosis(
        series: NasaPowerAgroSeries,
        location: AgriculturalLocation,
        context: SoilConsultationContext
    ): SoilDiagnosisReport = conservationEngine.evaluate(series, location, context)

    private suspend fun fetchAndDeduplicate(
        location: AgriculturalLocation,
        period: NasaPowerPeriod,
        cellPeriodKey: String
    ): NasaPowerAgroSeries {
        val deferred = inFlightMutex.withLock {
            inFlightByKey[cellPeriodKey] ?: networkScope.async {
                try {
                    nasaPowerService.fetchHistoricalSeries(location, period)
                } finally {
                    inFlightMutex.withLock {
                        inFlightByKey.remove(cellPeriodKey)
                    }
                }
            }.also { inFlightByKey[cellPeriodKey] = it }
        }
        return deferred.await()
    }

    private suspend fun readCachedSeries(
        cellPeriodKey: String,
        location: AgriculturalLocation
    ): NasaPowerAgroSeries? = withContext(Dispatchers.IO) {
        val entity = nasaPowerCacheDao.getByCellPeriodKey(cellPeriodKey) ?: return@withContext null
        runCatching {
            seriesAdapter.fromJson(entity.seriesJson)?.copy(
                locationId = location.id,
                departmentName = location.departmentName,
                provinceName = location.provinceName,
                municipalityName = location.municipalityName,
                communityName = location.communityName,
                parcelaName = location.parcelaName,
                ecologicalRegion = location.ecologicalRegion,
                sourceName = "Caché local Room (NASA POWER)"
            )
        }.getOrNull()
    }

    private suspend fun saveSeriesToCache(series: NasaPowerAgroSeries) = withContext(Dispatchers.IO) {
        val json = seriesAdapter.toJson(series)
        val entity = NasaPowerCacheEntity(
            cellPeriodKey = series.cellPeriodKey,
            locationId = series.locationId,
            departmentName = series.departmentName,
            provinceName = series.provinceName,
            municipalityName = series.municipalityName,
            communityName = series.communityName,
            parcelaName = series.parcelaName,
            latitude = series.queriedLatitude,
            longitude = series.queriedLongitude,
            periodDays = series.periodDays,
            fetchedAtMillis = series.fetchedAtMillis,
            latestObservationDateIso = series.latestObservationDateIso,
            seriesJson = json
        )
        nasaPowerCacheDao.upsert(entity)
    }
}
