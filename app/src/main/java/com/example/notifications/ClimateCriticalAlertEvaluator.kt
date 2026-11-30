package com.example.notifications

import com.example.model.SoilReport
import com.example.model.WeatherReport
import java.util.Locale

enum class CriticalConditionType(val label: String) {
    FROST_IMMINENT("Helada inminente"),
    EXCESS_HUMIDITY("Exceso de humedad"),
    SEVERE_WIND("Viento fuerte"),
    EXTREME_HEAT("Calor extremo")
}

data class CriticalClimateAlertAssessment(
    val isCritical: Boolean,
    val types: Set<CriticalConditionType>,
    val fingerprint: String,
    val title: String,
    val shortSummary: String,
    val expandedBody: String
)

object ClimateCriticalAlertEvaluator {

    const val FROST_MIN_TEMP_THRESHOLD_C = 1.5
    const val FROST_CURRENT_TEMP_THRESHOLD_C = 2.5
    const val EXCESS_AIR_HUMIDITY_PCT = 82
    const val EXCESS_RAIN_MM = 8.0
    const val EXCESS_SOIL_SURFACE_PCT = 80
    const val EXCESS_SOIL_ROOT_PCT = 82
    const val SEVERE_WIND_KMH = 30.0
    const val EXTREME_HEAT_C = 35.0

    fun evaluate(
        weather: WeatherReport,
        soil: SoilReport? = null
    ): CriticalClimateAlertAssessment {
        val types = linkedSetOf<CriticalConditionType>()
        val reasons = mutableListOf<String>()
        val actions = mutableListOf<String>()

        val latestTrendMin = weather.trendPoints().lastOrNull()?.minTempC
        val effectiveMinTemp = if (latestTrendMin != null) {
            minOf(weather.minTempC, latestTrendMin)
        } else {
            weather.minTempC
        }

        if (effectiveMinTemp <= FROST_MIN_TEMP_THRESHOLD_C ||
            weather.currentTempC <= FROST_CURRENT_TEMP_THRESHOLD_C
        ) {
            types += CriticalConditionType.FROST_IMMINENT
            reasons += String.format(
                Locale.US,
                "Helada inminente (mín %.1f °C / actual %.1f °C)",
                effectiveMinTemp,
                weather.currentTempC
            )
            actions += "Prepara humo controlado con paja húmeda o riego ligero en surcos antes de medianoche para proteger papa, quinua y hortalizas."
        }

        val highAirHumidity = weather.humidityPct >= EXCESS_AIR_HUMIDITY_PCT
        val heavyRain = weather.precipitationMm >= EXCESS_RAIN_MM
        val highSoilSurface = (soil?.surfaceMoisturePct ?: 0) >= EXCESS_SOIL_SURFACE_PCT
        val highSoilRoot = (soil?.rootZoneMoisturePct ?: 0) >= EXCESS_SOIL_ROOT_PCT

        if (highAirHumidity || heavyRain || highSoilSurface || highSoilRoot) {
            types += CriticalConditionType.EXCESS_HUMIDITY
            val details = buildList {
                if (highAirHumidity) add("${weather.humidityPct}% HR")
                if (heavyRain) add(String.format(Locale.US, "%.1f mm lluvia", weather.precipitationMm))
                if (highSoilSurface) add("${soil?.surfaceMoisturePct}% suelo sup.")
                if (highSoilRoot) add("${soil?.rootZoneMoisturePct}% zona radicular")
            }.joinToString(", ")
            reasons += "Exceso de humedad ($details)"
            actions += "Limpia zanjas de drenaje, evita fumigación sin adherente y vigila hongos (Rancha/Mildiu/Mancha chocolate)."
        }

        if (weather.windSpeedKmh >= SEVERE_WIND_KMH) {
            types += CriticalConditionType.SEVERE_WIND
            reasons += String.format(Locale.US, "Vientos fuertes (%.0f km/h)", weather.windSpeedKmh)
            actions += "Suspende toda aspersión foliar por deriva y revisa el aporque contra acame."
        }

        if (weather.maxTempC >= EXTREME_HEAT_C) {
            types += CriticalConditionType.EXTREME_HEAT
            reasons += String.format(Locale.US, "Calor extremo (%.1f °C máx.)", weather.maxTempC)
            actions += "No apliques azufre ni agroquímicos al mediodía; prioriza riego en horas frescas."
        }

        if (types.isEmpty()) {
            return CriticalClimateAlertAssessment(
                isCritical = false,
                types = emptySet(),
                fingerprint = "${weather.provinceId}|NONE",
                title = "Clima estable en ${weather.provinceName}",
                shortSummary = "Sin alertas críticas activas en ${weather.provinceName}.",
                expandedBody = "Condiciones dentro de rangos normales para ${weather.pisoEcologico}."
            )
        }

        val primaryTitle = when {
            types.contains(CriticalConditionType.FROST_IMMINENT) &&
                types.contains(CriticalConditionType.EXCESS_HUMIDITY) ->
                "Alerta crítica: Helada y exceso de humedad en ${weather.provinceName}"
            types.contains(CriticalConditionType.FROST_IMMINENT) ->
                "Helada inminente en ${weather.provinceName} (${String.format(Locale.US, "%.1f", effectiveMinTemp)} °C)"
            types.contains(CriticalConditionType.EXCESS_HUMIDITY) ->
                "Exceso de humedad en ${weather.provinceName} (${weather.humidityPct}% HR)"
            types.contains(CriticalConditionType.SEVERE_WIND) ->
                "Vientos fuertes en ${weather.provinceName} (${String.format(Locale.US, "%.0f", weather.windSpeedKmh)} km/h)"
            else ->
                "Alerta térmica en ${weather.provinceName}"
        }

        val shortSummary = reasons.joinToString(" · ")
        val expandedBody = buildString {
            append("${weather.provinceName}, ${weather.departmentName} (${weather.pisoEcologico}): ")
            append(reasons.joinToString("; "))
            append(".\n")
            append(actions.joinToString(" "))
        }

        val fingerprint = "${weather.provinceId}|" + types.map { it.name }.sorted().joinToString(",")

        return CriticalClimateAlertAssessment(
            isCritical = true,
            types = types,
            fingerprint = fingerprint,
            title = primaryTitle,
            shortSummary = shortSummary,
            expandedBody = expandedBody
        )
    }

    fun buildSimulationPreviewAssessment(
        weather: WeatherReport,
        soil: SoilReport? = null
    ): CriticalClimateAlertAssessment {
        val live = evaluate(weather, soil)
        if (live.isCritical) return live

        return CriticalClimateAlertAssessment(
            isCritical = true,
            types = setOf(CriticalConditionType.FROST_IMMINENT, CriticalConditionType.EXCESS_HUMIDITY),
            fingerprint = "${weather.provinceId}|PREVIEW",
            title = "[Prueba] Helada y humedad crítica en ${weather.provinceName}",
            shortSummary = "Simulación de alerta: mín -1.5 °C · humedad 88% HR",
            expandedBody = "Vista previa de alerta crítica para ${weather.provinceName} (${weather.pisoEcologico}). " +
                "Ante heladas ≤ 1.5 °C o exceso de humedad ≥ 82%, recibirás este aviso automáticamente incluso con la app cerrada."
        )
    }
}
