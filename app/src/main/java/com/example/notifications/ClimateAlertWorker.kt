package com.example.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.BoliviaLocations
import com.example.data.local.JarkaYapuDatabase
import com.example.data.repository.LocationRepository
import com.example.data.repository.WeatherRepository
import com.example.model.NasaPowerAgroSeries
import com.example.model.NasaPowerPeriod
import com.example.network.ClimaBoliviaService
import com.example.network.OpenMeteoService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ClimateAlertWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return executeActiveLocationMonitoringCheck(
            context = applicationContext,
            openMeteoService = OpenMeteoService()
        )
    }

    companion object {
        private const val PREFS_NAME = "jarka_yapu_prefs"
        private const val KEY_BOLIVIA_DEPARTMENT_ID = "selected_bolivia_department"
        private const val KEY_BOLIVIA_PROVINCE_ID = "selected_bolivia_province"

        internal suspend fun executeActiveLocationMonitoringCheck(
            context: Context,
            openMeteoService: OpenMeteoService = OpenMeteoService(),
            ignoreCooldown: Boolean = false
        ): Result {
            if (!ClimateNotificationHelper.isAlertsEnabled(context)) {
                return Result.success()
            }

            val location = LocationRepository.getInstance(context).ensureInitialized()
            val db = JarkaYapuDatabase.getInstance(context)
            val weatherRepo = WeatherRepository(
                weatherCacheDao = db.weatherCacheDao(),
                openMeteoService = openMeteoService
            )

            val forecast = try {
                openMeteoService.fetchForecast(location)
            } catch (_: Exception) {
                weatherRepo.getCachedForecastSnapshot(location)
            } ?: run {
                ClimateNotificationHelper.recordCheckStatus(
                    context = context,
                    status = "Chequeo en ${location.municipalityName}: sin pronóstico Open-Meteo en caché (requiere conexión)."
                )
                return Result.retry()
            }

            val soilSeries = withContext(Dispatchers.IO) {
                val cellKey = NasaPowerAgroSeries.buildCellPeriodKey(
                    latitude = location.latitude,
                    longitude = location.longitude,
                    periodDays = NasaPowerPeriod.DAYS_30.days
                )
                val cachedEntity = db.nasaPowerCacheDao().getByCellPeriodKey(cellKey) ?: return@withContext null
                runCatching {
                    OpenMeteoService.moshi.adapter(NasaPowerAgroSeries::class.java)
                        .fromJson(cachedEntity.seriesJson)
                }.getOrNull()
            }

            val assessment = ClimateCriticalAlertEvaluator.evaluate(forecast, soilSeries)
            if (assessment.isCritical) {
                ClimateNotificationHelper.showCriticalClimateAlertForLocation(
                    context = context,
                    location = location,
                    assessment = assessment,
                    ignoreCooldown = ignoreCooldown
                )
            } else {
                ClimateNotificationHelper.recordCheckStatus(
                    context = context,
                    status = "Último chequeo Open-Meteo en ${location.municipalityName}: condiciones normales"
                )
            }

            return Result.success()
        }

        @Deprecated(
            message = "Usar executeActiveLocationMonitoringCheck con LocationRepository y OpenMeteoService."
        )
        internal suspend fun executeMonitoringCheck(
            context: Context,
            climaService: ClimaBoliviaService,
            ignoreCooldown: Boolean = false
        ): Result {
            if (!ClimateNotificationHelper.isAlertsEnabled(context)) {
                return Result.success()
            }

            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val deptId = prefs.getString(KEY_BOLIVIA_DEPARTMENT_ID, BoliviaLocations.DEFAULT_DEPARTMENT_ID)
            val provId = prefs.getString(KEY_BOLIVIA_PROVINCE_ID, BoliviaLocations.DEFAULT_PROVINCE_ID)
            val dep = BoliviaLocations.findDepartamento(deptId)
            val prov = BoliviaLocations.findProvincia(provId)

            val db = JarkaYapuDatabase.getInstance(context)
            val weatherDao = db.weatherReportDao()
            val soilDao = db.soilReportDao()

            val weather = try {
                val fresh = climaService.fetchWeatherForProvince(dep, prov)
                weatherDao.upsert(fresh)
                fresh
            } catch (_: Exception) {
                weatherDao.getByProvince(prov.id)
            } ?: return Result.retry()

            val soil = runCatching { soilDao.getByProvince(prov.id) }.getOrNull()
            val assessment = ClimateCriticalAlertEvaluator.evaluate(weather, soil)

            if (assessment.isCritical) {
                ClimateNotificationHelper.showCriticalClimateAlert(
                    context = context,
                    weather = weather,
                    assessment = assessment,
                    ignoreCooldown = ignoreCooldown
                )
            } else {
                ClimateNotificationHelper.recordCheckStatus(
                    context = context,
                    status = "Último chequeo en ${prov.nombre}: condiciones normales"
                )
            }

            return Result.success()
        }
    }
}
