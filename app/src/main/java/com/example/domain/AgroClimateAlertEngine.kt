package com.example.domain

import com.example.model.AgriculturalWeatherForecast
import com.example.model.AgroAlertRiskLevel
import com.example.model.AgroAlertType
import com.example.model.AgroClimateAlert
import com.example.model.CropAlertProfile
import java.util.Locale

data class AgroAlertThresholds(
    val frostCriticalTempC: Double = 0.0,
    val frostWarningTempC: Double = 2.0,
    val strongWindSpeedKmh: Double = 25.0,
    val strongWindGustKmh: Double = 38.0,
    val heavyRainDailyMm: Double = 10.0,
    val rainHourlyMm: Double = 2.5,
    val rainProbabilityPct: Int = 70,
    val highTempThresholdC: Double = 28.0,
    val sprayingWindMaxKmh: Double = 18.0,
    val sprayingGustMaxKmh: Double = 26.0,
    val sprayingRainProbMaxPct: Int = 50,
    val deficitMinDaysRequired: Int = 4,
    val deficitNetEt0MinusRainMm: Double = 14.0,
    val deficitLowHumidityPct: Int = 45
) {
    companion object {
        fun forProfileAndRegion(
            profile: CropAlertProfile,
            ecologicalRegion: String?
        ): AgroAlertThresholds {
            val isLlanoOrChaco = ecologicalRegion?.contains("Llano", ignoreCase = true) == true ||
                ecologicalRegion?.contains("Chaco", ignoreCase = true) == true
            val isValle = ecologicalRegion?.contains("Valle", ignoreCase = true) == true
            val baseHighTemp = when {
                isLlanoOrChaco -> 34.0
                isValle -> 30.0
                else -> 24.5
            }

            return when (profile) {
                CropAlertProfile.PAPA -> AgroAlertThresholds(
                    frostCriticalTempC = 0.0,
                    frostWarningTempC = 2.5,
                    highTempThresholdC = baseHighTemp
                )
                CropAlertProfile.QUINUA -> AgroAlertThresholds(
                    frostCriticalTempC = -1.5,
                    frostWarningTempC = 1.0,
                    highTempThresholdC = baseHighTemp + 1.5,
                    deficitNetEt0MinusRainMm = 18.0
                )
                CropAlertProfile.HABA -> AgroAlertThresholds(
                    frostCriticalTempC = 0.0,
                    frostWarningTempC = 2.0,
                    highTempThresholdC = baseHighTemp - 1.0
                )
                CropAlertProfile.MAIZ -> AgroAlertThresholds(
                    frostCriticalTempC = 1.0,
                    frostWarningTempC = 3.0,
                    highTempThresholdC = if (isLlanoOrChaco) 35.0 else 31.0
                )
                CropAlertProfile.SOYA_ORIENTE -> AgroAlertThresholds(
                    frostCriticalTempC = 2.0,
                    frostWarningTempC = 5.0,
                    highTempThresholdC = 35.5,
                    heavyRainDailyMm = 18.0
                )
                CropAlertProfile.HORTALIZAS -> AgroAlertThresholds(
                    frostCriticalTempC = 0.5,
                    frostWarningTempC = 2.5,
                    highTempThresholdC = baseHighTemp - 1.5,
                    deficitNetEt0MinusRainMm = 11.0
                )
                CropAlertProfile.GENERAL_ANDINO -> AgroAlertThresholds(
                    highTempThresholdC = baseHighTemp
                )
            }
        }
    }
}

class AgroClimateAlertEngine {

    fun evaluateAlerts(
        forecast: AgriculturalWeatherForecast,
        cropProfile: CropAlertProfile = CropAlertProfile.GENERAL_ANDINO,
        customThresholds: AgroAlertThresholds? = null
    ): List<AgroClimateAlert> {
        val thresholds = customThresholds ?: AgroAlertThresholds.forProfileAndRegion(
            profile = cropProfile,
            ecologicalRegion = forecast.ecologicalRegion
        )
        val locationLabel = forecast.fullLocationHierarchy()
        val alerts = mutableListOf<AgroClimateAlert>()

        evaluateFrostAlert(forecast, cropProfile, thresholds, locationLabel)?.let(alerts::add)
        evaluateWindAlert(forecast, thresholds, locationLabel)?.let(alerts::add)
        evaluateRainAlert(forecast, thresholds, locationLabel)?.let(alerts::add)
        evaluateHighTempAlert(forecast, cropProfile, thresholds, locationLabel)?.let(alerts::add)
        evaluateSprayingAndWorkWindow(forecast, thresholds, locationLabel)?.let(alerts::add)
        evaluateMultiDayWaterDeficit(forecast, thresholds, locationLabel)?.let(alerts::add)

        return alerts.sortedBy { it.riskLevel.sortOrder }
    }

    private fun evaluateFrostAlert(
        forecast: AgriculturalWeatherForecast,
        cropProfile: CropAlertProfile,
        t: AgroAlertThresholds,
        locationLabel: String
    ): AgroClimateAlert? {
        val next24h = forecast.hourlyForecast.take(24)
        val next3Days = forecast.dailyForecast.take(3)
        val minHourly = next24h.minByOrNull { it.temperatureC }
        val minDaily = next3Days.minByOrNull { it.tempMinC }

        val lowestTemp = listOfNotNull(minHourly?.temperatureC, minDaily?.tempMinC).minOrNull()
            ?: forecast.current.temperatureC

        if (lowestTemp > t.frostWarningTempC) return null

        val risk = if (lowestTemp <= t.frostCriticalTempC) {
            AgroAlertRiskLevel.CRITICO
        } else {
            AgroAlertRiskLevel.ALTO
        }
        val window = if (minHourly != null && minHourly.temperatureC <= t.frostWarningTempC) {
            "Próximas 24h (${minHourly.hourLabel})"
        } else {
            "${minDaily?.dayLabel ?: "Próximos días"} (${minDaily?.dateIso.orEmpty()})"
        }

        return AgroClimateAlert(
            id = "alert_frost_${forecast.locationId}",
            type = AgroAlertType.HELADA,
            riskLevel = risk,
            locationLabel = locationLabel,
            dateTimeLabel = window,
            meteorologicalVariable = "Temperatura mínima a 2 m (temperature_2m_min)",
            forecastedValue = String.format(Locale.US, "%.1f °C", lowestTemp),
            appliedThreshold = String.format(
                Locale.US,
                "Preventivo ≤ %.1f °C · Crítico ≤ %.1f °C (%s)",
                t.frostWarningTempC,
                t.frostCriticalTempC,
                cropProfile.displayName
            ),
            explanation = "El pronóstico proyecta un descenso térmico nocturno o de madrugada que puede causar daño por enfriamiento o helada en brotes y hojas de ${cropProfile.displayName}.",
            preventiveRecommendation = "Realiza riego ligero por surco al atardecer si hay agua disponible, cubre almácigos o brotes tiernos y prepara humo controlado con rastrojo húmedo en bordes expuestos."
        )
    }

    private fun evaluateWindAlert(
        forecast: AgriculturalWeatherForecast,
        t: AgroAlertThresholds,
        locationLabel: String
    ): AgroClimateAlert? {
        val next24h = forecast.hourlyForecast.take(24)
        val peakHourly = next24h.maxByOrNull { maxOf(it.windGustsKmh, it.windSpeedKmh) }
        val peakSpeed = maxOf(
            forecast.current.windSpeedKmh,
            peakHourly?.windSpeedKmh ?: 0.0,
            forecast.dailyForecast.take(2).maxOfOrNull { it.windSpeedMaxKmh } ?: 0.0
        )
        val peakGust = maxOf(
            forecast.current.windGustsKmh,
            peakHourly?.windGustsKmh ?: 0.0,
            forecast.dailyForecast.take(2).maxOfOrNull { it.windGustsMaxKmh } ?: 0.0
        )

        if (peakSpeed < t.strongWindSpeedKmh && peakGust < t.strongWindGustKmh) return null

        val risk = if (peakGust >= t.strongWindGustKmh + 12.0 || peakSpeed >= t.strongWindSpeedKmh + 12.0) {
            AgroAlertRiskLevel.ALTO
        } else {
            AgroAlertRiskLevel.MODERADO
        }

        val timeText = peakHourly?.hourLabel?.let { "Hoy / próximas 24h ($it)" } ?: "Condición actual / hoy"

        return AgroClimateAlert(
            id = "alert_wind_${forecast.locationId}",
            type = AgroAlertType.VIENTO_FUERTE,
            riskLevel = risk,
            locationLabel = locationLabel,
            dateTimeLabel = timeText,
            meteorologicalVariable = "Viento y ráfagas a 10 m (wind_speed_10m / wind_gusts_10m)",
            forecastedValue = String.format(Locale.US, "Viento %.0f km/h · Ráfagas %.0f km/h", peakSpeed, peakGust),
            appliedThreshold = String.format(
                Locale.US,
                "Viento ≥ %.0f km/h o ráfagas ≥ %.0f km/h",
                t.strongWindSpeedKmh,
                t.strongWindGustKmh
            ),
            explanation = "Las ráfagas previstas incrementan la deriva de aplicaciones, la evapotranspiración superficial y el acame en tallos altos.",
            preventiveRecommendation = "Aporca plantas jóvenes para dar firmeza radicular, revisa coberturas y reprograma pulverizaciones para horas de menor viento."
        )
    }

    private fun evaluateRainAlert(
        forecast: AgriculturalWeatherForecast,
        t: AgroAlertThresholds,
        locationLabel: String
    ): AgroClimateAlert? {
        val next48hDaily = forecast.dailyForecast.take(3)
        val peakDailyRain = next48hDaily.maxByOrNull { it.precipitationSumMm }
        val peakProb = next48hDaily.maxOfOrNull { it.precipitationProbabilityMaxPct } ?: 0
        val peakHourlyRain = forecast.hourlyForecast.take(24).maxByOrNull { it.precipitationMm }

        val dailySum = peakDailyRain?.precipitationSumMm ?: 0.0
        val hourlyMm = peakHourlyRain?.precipitationMm ?: forecast.current.precipitationMm

        val triggered = dailySum >= t.heavyRainDailyMm ||
            hourlyMm >= t.rainHourlyMm ||
            (peakProb >= t.rainProbabilityPct && dailySum >= 3.0)

        if (!triggered) return null

        val risk = when {
            dailySum >= t.heavyRainDailyMm * 2.0 || hourlyMm >= 8.0 -> AgroAlertRiskLevel.ALTO
            else -> AgroAlertRiskLevel.MODERADO
        }

        return AgroClimateAlert(
            id = "alert_rain_${forecast.locationId}",
            type = AgroAlertType.LLUVIA,
            riskLevel = risk,
            locationLabel = locationLabel,
            dateTimeLabel = peakDailyRain?.let { "${it.dayLabel} (${it.dateIso})" } ?: "Próximas 24–48h",
            meteorologicalVariable = "Precipitación acumulada y probabilidad (precipitation_sum / probability)",
            forecastedValue = String.format(Locale.US, "%.1f mm/día · Prob. %d%%", dailySum, peakProb),
            appliedThreshold = String.format(
                Locale.US,
                "Lluvia ≥ %.1f mm/día, ≥ %.1f mm/h o prob. ≥ %d%%",
                t.heavyRainDailyMm,
                t.rainHourlyMm,
                t.rainProbabilityPct
            ),
            explanation = "El volumen o probabilidad de precipitación previsto puede lavar tratamientos foliares recientes, saturar surcos mal drenados y favorecer hongos foliares.",
            preventiveRecommendation = "Limpia acequias y desagües de la parcela antes de la lluvia y pospón aplicaciones foliares hasta después del evento."
        )
    }

    private fun evaluateHighTempAlert(
        forecast: AgriculturalWeatherForecast,
        cropProfile: CropAlertProfile,
        t: AgroAlertThresholds,
        locationLabel: String
    ): AgroClimateAlert? {
        val peakDay = forecast.dailyForecast.take(4).maxByOrNull { it.tempMaxC } ?: return null
        if (peakDay.tempMaxC < t.highTempThresholdC) return null

        val risk = if (peakDay.tempMaxC >= t.highTempThresholdC + 4.0) {
            AgroAlertRiskLevel.ALTO
        } else {
            AgroAlertRiskLevel.MODERADO
        }

        return AgroClimateAlert(
            id = "alert_high_temp_${forecast.locationId}",
            type = AgroAlertType.TEMPERATURA_ELEVADA,
            riskLevel = risk,
            locationLabel = locationLabel,
            dateTimeLabel = "${peakDay.dayLabel} (${peakDay.dateIso})",
            meteorologicalVariable = "Temperatura máxima diaria (temperature_2m_max)",
            forecastedValue = String.format(Locale.US, "%.1f °C", peakDay.tempMaxC),
            appliedThreshold = String.format(
                Locale.US,
                "Máxima ≥ %.1f °C (%s)",
                t.highTempThresholdC,
                cropProfile.displayName
            ),
            explanation = "Temperaturas diurnas por encima del rango óptimo de la zona aceleran el estrés térmico, la transpiración y la pérdida rápida de humedad.",
            preventiveRecommendation = "Realiza riegos o aplicaciones temprano (06:00–09:00) o al atardecer; evita pulverizar al mediodía para prevenir quemadura foliar."
        )
    }

    private fun evaluateSprayingAndWorkWindow(
        forecast: AgriculturalWeatherForecast,
        t: AgroAlertThresholds,
        locationLabel: String
    ): AgroClimateAlert? {
        val next12h = forecast.hourlyForecast.take(12)
        val currentWind = forecast.current.windSpeedKmh
        val currentGust = forecast.current.windGustsKmh
        val maxRainProb12h = next12h.maxOfOrNull { it.precipitationProbabilityPct } ?: 0
        val maxWind12h = maxOf(currentWind, next12h.maxOfOrNull { it.windSpeedKmh } ?: 0.0)
        val maxGust12h = maxOf(currentGust, next12h.maxOfOrNull { it.windGustsKmh } ?: 0.0)
        val activeRain = forecast.current.precipitationMm > 0.2 || next12h.any { it.precipitationMm >= 0.8 }

        val unfavorableReasons = mutableListOf<String>()
        if (maxWind12h > t.sprayingWindMaxKmh || maxGust12h > t.sprayingGustMaxKmh) {
            unfavorableReasons.add(
                String.format(Locale.US, "viento/ráfagas hasta %.0f/%.0f km/h", maxWind12h, maxGust12h)
            )
        }
        if (activeRain || maxRainProb12h >= t.sprayingRainProbMaxPct) {
            unfavorableReasons.add("probabilidad de lluvia de $maxRainProb12h% con riesgo de lavado")
        }

        val labelDisclaimer =
            "Verifica siempre la etiqueta del producto, el periodo de carencia y las restricciones agronómicas del técnico antes de aplicar."

        if (unfavorableReasons.isEmpty()) {
            return AgroClimateAlert(
                id = "alert_work_window_${forecast.locationId}",
                type = AgroAlertType.LABORES_DESFAVORABLES,
                riskLevel = AgroAlertRiskLevel.BAJO,
                locationLabel = locationLabel,
                dateTimeLabel = "Ventana próximas 12h",
                meteorologicalVariable = "Viento (10 m), ráfagas y probabilidad de lluvia horaria",
                forecastedValue = String.format(
                    Locale.US,
                    "Viento %.0f km/h · Ráfagas %.0f km/h · Lluvia %d%%",
                    maxWind12h,
                    maxGust12h,
                    maxRainProb12h
                ),
                appliedThreshold = String.format(
                    Locale.US,
                    "Desfavorable si viento > %.0f km/h, ráfagas > %.0f km/h o lluvia ≥ %d%%",
                    t.sprayingWindMaxKmh,
                    t.sprayingGustMaxKmh,
                    t.sprayingRainProbMaxPct
                ),
                explanation = "Las próximas 12 horas no muestran exceso de viento ni alta probabilidad de lluvia inmediata, aunque las condiciones microclimáticas en parcela pueden variar.",
                preventiveRecommendation = "Prioriza labores en las primeras horas de la mañana con calma atmosférica. $labelDisclaimer"
            )
        }

        return AgroClimateAlert(
            id = "alert_work_window_${forecast.locationId}",
            type = AgroAlertType.LABORES_DESFAVORABLES,
            riskLevel = AgroAlertRiskLevel.ALTO,
            locationLabel = locationLabel,
            dateTimeLabel = "Próximas 12h",
            meteorologicalVariable = "Viento, ráfagas y precipitación horaria",
            forecastedValue = String.format(
                Locale.US,
                "Viento %.0f km/h · Ráfagas %.0f km/h · Prob. lluvia %d%%",
                maxWind12h,
                maxGust12h,
                maxRainProb12h
            ),
            appliedThreshold = String.format(
                Locale.US,
                "Viento > %.0f km/h, ráfagas > %.0f km/h o prob. lluvia ≥ %d%%",
                t.sprayingWindMaxKmh,
                t.sprayingGustMaxKmh,
                t.sprayingRainProbMaxPct
            ),
            explanation = "Condiciones poco favorables para aplicaciones foliares o pulverización por ${unfavorableReasons.joinToString(" y ")}.",
            preventiveRecommendation = "Suspende o reprograma pulverizaciones para evitar deriva y lavado del tratamiento. $labelDisclaimer"
        )
    }

    /**
     * Evalúa déficit hídrico únicamente con balance multidiario (ET0 FAO - precipitación acumulada + humedad),
     * nunca a partir de un único día seco.
     */
    private fun evaluateMultiDayWaterDeficit(
        forecast: AgriculturalWeatherForecast,
        t: AgroAlertThresholds,
        locationLabel: String
    ): AgroClimateAlert? {
        val windowDays = forecast.dailyForecast.take(7)
        if (windowDays.size < t.deficitMinDaysRequired) return null

        val totalEt0Mm = windowDays.sumOf { it.et0FaoEvapotranspirationMm }
        val totalRainMm = windowDays.sumOf { it.precipitationSumMm }
        val netDeficitMm = totalEt0Mm - totalRainMm
        val rainyDaysCount = windowDays.count { it.precipitationSumMm >= 2.0 }
        val meanHourlyHumidity = forecast.hourlyForecast
            .take(72)
            .map { it.relativeHumidityPct }
            .takeIf { it.isNotEmpty() }
            ?.average()
            ?: forecast.current.relativeHumidityPct.toDouble()

        val multiDayDeficitDetected = netDeficitMm >= t.deficitNetEt0MinusRainMm &&
            rainyDaysCount <= 1 &&
            meanHourlyHumidity <= (t.deficitLowHumidityPct + 12)

        if (!multiDayDeficitDetected) return null

        val risk = if (netDeficitMm >= t.deficitNetEt0MinusRainMm * 1.6 && meanHourlyHumidity <= t.deficitLowHumidityPct) {
            AgroAlertRiskLevel.ALTO
        } else {
            AgroAlertRiskLevel.MODERADO
        }

        return AgroClimateAlert(
            id = "alert_water_deficit_${forecast.locationId}",
            type = AgroAlertType.DEFICIT_HIDRICO,
            riskLevel = risk,
            locationLabel = locationLabel,
            dateTimeLabel = "Balance acumulado (${windowDays.size} días)",
            meteorologicalVariable = "Balance multidiario ET0 FAO vs. lluvia acumulada y humedad relativa",
            forecastedValue = String.format(
                Locale.US,
                "ET0 %.1f mm vs. Lluvia %.1f mm (balance -%.1f mm · Hum. media %.0f%%)",
                totalEt0Mm,
                totalRainMm,
                netDeficitMm,
                meanHourlyHumidity
            ),
            appliedThreshold = String.format(
                Locale.US,
                "Ventana ≥ %d días, (ET0 - lluvia) ≥ %.1f mm y ≤ 1 día con lluvia ≥ 2 mm",
                t.deficitMinDaysRequired,
                t.deficitNetEt0MinusRainMm
            ),
            explanation = "El balance atmosférico de varios días seguidos indica demanda evaporativa superior a la lluvia esperada; esto sugiere posible estrés hídrico progresivo que debe confirmarse verificando la humedad del suelo.",
            preventiveRecommendation = "Revisa humedad en zona radicular (módulo Suelos / tacto en surco), conserva cobertura vegetal y programa riego de auxilio en horas frescas si la humedad radicular es baja."
        )
    }

    fun buildCrossClimateSummary(
        forecast: AgriculturalWeatherForecast,
        alerts: List<AgroClimateAlert>,
        cropName: String = ""
    ): String {
        val primaryAlert = alerts.firstOrNull { it.riskLevel == AgroAlertRiskLevel.CRITICO || it.riskLevel == AgroAlertRiskLevel.ALTO }
            ?: alerts.firstOrNull()
        val locShort = buildList {
            if (forecast.municipalityName.isNotBlank()) add(forecast.municipalityName)
            if (forecast.communityName.isNotBlank()) add(forecast.communityName)
        }.joinToString(" · ").ifBlank { forecast.provinceName }

        val tempToday = forecast.todayForecast()?.let {
            String.format(Locale.US, "Mín %.1f °C / Máx %.1f °C", it.tempMinC, it.tempMaxC)
        } ?: String.format(Locale.US, "Actual %.1f °C", forecast.current.temperatureC)

        return if (primaryAlert != null) {
            val cropPrefix = if (cropName.isNotBlank()) "Para $cropName en $locShort" else "En $locShort"
            "$cropPrefix (Open-Meteo · $tempToday, viento ${forecast.current.windSpeedKmh.toInt()} km/h): " +
                "${primaryAlert.type.displayName} [${primaryAlert.riskLevel.label}] — ${primaryAlert.preventiveRecommendation}"
        } else {
            "Open-Meteo en $locShort ($tempToday, humedad ${forecast.current.relativeHumidityPct}%): " +
                "sin alertas críticas inmediatas. Verifica siempre la etiqueta del producto y condiciones locales antes de aplicar."
        }
    }
}
