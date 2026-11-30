package com.example.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.BoliviaLocations
import com.example.data.local.JarkaYapuDatabase
import com.example.network.ClimaBoliviaService

class ClimateAlertWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return executeMonitoringCheck(
            context = applicationContext,
            climaService = ClimaBoliviaService()
        )
    }

    companion object {
        private const val PREFS_NAME = "jarka_yapu_prefs"
        private const val KEY_BOLIVIA_DEPARTMENT_ID = "selected_bolivia_department"
        private const val KEY_BOLIVIA_PROVINCE_ID = "selected_bolivia_province"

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
