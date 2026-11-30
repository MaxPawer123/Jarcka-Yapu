package com.example.network

import com.example.data.DepartamentoBolivia
import com.example.data.PisoEcologico
import com.example.data.ProvinciaBolivia
import com.example.model.UrgencyLevel
import com.example.model.WeatherReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

class ClimaBoliviaService(
    private val httpGet: (String) -> String = ::defaultHttpGet
) {

    suspend fun fetchWeatherForProvince(
        departamento: DepartamentoBolivia,
        provincia: ProvinciaBolivia
    ): WeatherReport = withContext(Dispatchers.IO) {
        val url = String.format(
            Locale.US,
            "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f" +
                "&current=temperature_2m,relative_humidity_2m,precipitation,wind_speed_10m" +
                "&daily=temperature_2m_max,temperature_2m_min,relative_humidity_2m_mean,precipitation_sum,wind_speed_10m_max" +
                "&timezone=America%%2FLa_Paz&past_days=6&forecast_days=1",
            provincia.latitud,
            provincia.longitud
        )

        val rawJson = httpGet(url)
        parseOpenMeteoResponse(rawJson, departamento, provincia)
    }

    internal fun parseOpenMeteoResponse(
        rawJson: String,
        departamento: DepartamentoBolivia,
        provincia: ProvinciaBolivia
    ): WeatherReport {
        val json = JSONObject(rawJson)
        val current = json.optJSONObject("current")
            ?: throw IOException("Respuesta de Open-Meteo sin datos actuales.")
        val daily = json.optJSONObject("daily")

        val currentTemp = current.optDouble("temperature_2m", 12.0)
        val humidityPct = current.optInt("relative_humidity_2m", 55).coerceIn(0, 100)
        val currentPrecip = current.optDouble("precipitation", 0.0).coerceAtLeast(0.0)
        val currentWind = current.optDouble("wind_speed_10m", 10.0).coerceAtLeast(0.0)

        val timeArr = daily?.optJSONArray("time")
        val minArr = daily?.optJSONArray("temperature_2m_min")
        val maxArr = daily?.optJSONArray("temperature_2m_max")
        val humArr = daily?.optJSONArray("relative_humidity_2m_mean")
        val precipSumArr = daily?.optJSONArray("precipitation_sum")

        val todayIdx = ((minArr?.length() ?: 1) - 1).coerceAtLeast(0)
        val minTemp = minArr?.optDouble(todayIdx, currentTemp - 4.0) ?: (currentTemp - 4.0)
        val maxTemp = maxArr?.optDouble(todayIdx, currentTemp + 4.0) ?: (currentTemp + 4.0)
        val dailyPrecip = precipSumArr?.optDouble(todayIdx, currentPrecip) ?: currentPrecip
        val effectivePrecip = if (currentPrecip > 0.0) currentPrecip else dailyPrecip

        val parsedTrend = buildList {
            val count = listOfNotNull(timeArr?.length(), minArr?.length(), maxArr?.length()).minOrNull() ?: 0
            if (count >= 2) {
                val startIdx = (count - 7).coerceAtLeast(0)
                for (i in startIdx until count) {
                    val iso = timeArr?.optString(i).orEmpty()
                    val label = if (iso.length >= 10) "${iso.substring(8, 10)}/${iso.substring(5, 7)}" else "Día ${i + 1}"
                    val dMin = minArr?.optDouble(i, minTemp) ?: minTemp
                    val dMax = maxArr?.optDouble(i, maxTemp) ?: maxTemp
                    val dHum = humArr?.optInt(i, humidityPct) ?: humidityPct
                    add(String.format(Locale.US, "%s;%.1f;%.1f;%d", label, dMin, dMax, dHum.coerceIn(0, 100)))
                }
            }
        }.ifEmpty {
            buildSynthetic7DayTrend(minTemp, maxTemp, humidityPct)
        }

        val analysis = evaluateAgronomicClimate(
            piso = provincia.pisoEcologico,
            provinciaNombre = provincia.nombre,
            currentTempC = currentTemp,
            minTempC = minTemp,
            maxTempC = maxTemp,
            humidityPct = humidityPct,
            precipitationMm = effectivePrecip,
            windKmh = currentWind
        )

        return WeatherReport(
            provinceId = provincia.id,
            departmentId = departamento.id,
            departmentName = departamento.nombre,
            provinceName = provincia.nombre,
            pisoEcologico = provincia.pisoEcologico.displayName,
            latitude = provincia.latitud,
            longitude = provincia.longitud,
            currentTempC = currentTemp,
            minTempC = minTemp,
            maxTempC = maxTemp,
            humidityPct = humidityPct,
            precipitationMm = effectivePrecip,
            windSpeedKmh = currentWind,
            overallRisk = analysis.risk,
            summaryHeadline = analysis.headline,
            alerts = analysis.alerts,
            cropRecommendations = analysis.recommendations,
            weeklyTrendRaw = parsedTrend,
            timestamp = System.currentTimeMillis(),
            isOfflineFallback = false
        )
    }

    private fun buildSynthetic7DayTrend(minT: Double, maxT: Double, hum: Int): List<String> {
        val offsetsMin = listOf(-0.8, -0.4, 0.3, -1.1, -0.5, 0.4, 0.0)
        val offsetsMax = listOf(-0.6, 0.5, 0.9, -0.3, 0.4, 0.8, 0.0)
        val offsetsHum = listOf(4, -3, -6, 7, 3, -2, 0)
        val labels = listOf("D-6", "D-5", "D-4", "D-3", "D-2", "Ayer", "Hoy")
        return labels.indices.map { i ->
            String.format(
                Locale.US,
                "%s;%.1f;%.1f;%d",
                labels[i],
                minT + offsetsMin[i],
                maxT + offsetsMax[i],
                (hum + offsetsHum[i]).coerceIn(15, 98)
            )
        }
    }

    private data class OfflineWeatherSeed(
        val curr: Double,
        val minT: Double,
        val maxT: Double,
        val hum: Double,
        val precip: Double,
        val wind: Double
    )

    fun buildOfflineFallbackReport(
        departamento: DepartamentoBolivia,
        provincia: ProvinciaBolivia
    ): WeatherReport {
        val seed = when (provincia.pisoEcologico) {
            PisoEcologico.ALTIPLANO -> OfflineWeatherSeed(11.5, -1.5, 15.0, 52.0, 0.4, 22.0)
            PisoEcologico.VALLE -> OfflineWeatherSeed(19.0, 8.5, 24.5, 62.0, 1.8, 12.0)
            PisoEcologico.LLANO_CHACO -> OfflineWeatherSeed(28.5, 20.5, 33.0, 74.0, 4.5, 14.0)
        }
        val analysis = evaluateAgronomicClimate(
            piso = provincia.pisoEcologico,
            provinciaNombre = provincia.nombre,
            currentTempC = seed.curr,
            minTempC = seed.minT,
            maxTempC = seed.maxT,
            humidityPct = seed.hum.toInt(),
            precipitationMm = seed.precip,
            windKmh = seed.wind
        )
        return WeatherReport(
            provinceId = provincia.id,
            departmentId = departamento.id,
            departmentName = departamento.nombre,
            provinceName = provincia.nombre,
            pisoEcologico = provincia.pisoEcologico.displayName,
            latitude = provincia.latitud,
            longitude = provincia.longitud,
            currentTempC = seed.curr,
            minTempC = seed.minT,
            maxTempC = seed.maxT,
            humidityPct = seed.hum.toInt(),
            precipitationMm = seed.precip,
            windSpeedKmh = seed.wind,
            overallRisk = analysis.risk,
            summaryHeadline = analysis.headline,
            alerts = analysis.alerts,
            cropRecommendations = analysis.recommendations,
            weeklyTrendRaw = buildSynthetic7DayTrend(seed.minT, seed.maxT, seed.hum.toInt()),
            timestamp = System.currentTimeMillis(),
            isOfflineFallback = true
        )
    }

    private data class ClimateAnalysis(
        val risk: UrgencyLevel,
        val headline: String,
        val alerts: List<String>,
        val recommendations: List<String>
    )

    private fun evaluateAgronomicClimate(
        piso: PisoEcologico,
        provinciaNombre: String,
        currentTempC: Double,
        minTempC: Double,
        maxTempC: Double,
        humidityPct: Int,
        precipitationMm: Double,
        windKmh: Double
    ): ClimateAnalysis {
        val alerts = mutableListOf<String>()
        var risk = UrgencyLevel.BAJO

        if (minTempC <= 0.5) {
            risk = UrgencyLevel.ALTO
            alerts += "Helada nocturna (${format1(minTempC)} °C): Activar humo controlado con paja húmeda o riego ligero en surcos antes de medianoche."
        } else if (minTempC <= 3.5 && piso != PisoEcologico.LLANO_CHACO) {
            if (risk == UrgencyLevel.BAJO) risk = UrgencyLevel.MEDIO
            alerts += "Descenso térmico (${format1(minTempC)} °C): Proteger brotes tiernos de papa, haba o hortalizas en horas de madrugada."
        }

        if (precipitationMm >= 8.0) {
            risk = UrgencyLevel.ALTO
            alerts += "Lluvias fuertes (${format1(precipitationMm)} mm): Suspender fumigación foliar por lavado y limpiar zanjas de drenaje."
        } else if (precipitationMm >= 1.5) {
            if (risk == UrgencyLevel.BAJO) risk = UrgencyLevel.MEDIO
            alerts += "Lluvia registrada (${format1(precipitationMm)} mm): Usar adherente agrícola al aplicar bioinsumos y vigilar hongos (Mildiu/Rancha)."
        }

        if (windKmh >= 28.0) {
            risk = UrgencyLevel.ALTO
            alerts += "Vientos fuertes (${format0(windKmh)} km/h): Evitar aspersión por alta deriva y revisar aporque contra acame."
        } else if (windKmh >= 18.0) {
            if (risk == UrgencyLevel.BAJO) risk = UrgencyLevel.MEDIO
            alerts += "Viento moderado (${format0(windKmh)} km/h): Fumigar únicamente al amanecer (06:00–08:30) o al atardecer."
        }

        if (humidityPct <= 35 && precipitationMm < 0.5) {
            if (risk == UrgencyLevel.BAJO) risk = UrgencyLevel.MEDIO
            alerts += "Estrés hídrico y aire seco ($humidityPct% HR): Programar riego de auxilio en horas frescas para evitar marchitez."
        } else if (maxTempC >= 34.0) {
            if (risk == UrgencyLevel.BAJO) risk = UrgencyLevel.MEDIO
            alerts += "Calor intenso (${format1(maxTempC)} °C máx.): No aplicar agroquímicos ni azufre al mediodía para evitar quemadura foliar."
        }

        if (alerts.isEmpty()) {
            alerts += "Condiciones climáticas estables en $provinciaNombre: Ventana favorable para labores de aporque, deshierbe y aplicación de bioinsumos."
        }

        val recommendations = when (piso) {
            PisoEcologico.ALTIPLANO -> listOf(
                "Quinua y Cebada: ${if (minTempC <= 2.0) "Vigilar panoja en grano lechoso y proteger bordes con humo o bioestimulante de algas." else "Buen momento para aporque ligero y control preventivo de Kcona kcona al atardecer."}",
                "Papa y Haba: ${if (precipitationMm >= 1.5 || humidityPct >= 75) "Humedad elevada favorece Rancha y Mancha chocolate; inspeccionar envés de hojas." else "Mantener humedad uniforme en el surco para amortiguar frío nocturno (${format1(currentTempC)} °C actual)."}"
            )
            PisoEcologico.VALLE -> listOf(
                "Maíz y Papa de valle: ${if (precipitationMm >= 2.0) "Asegurar drenaje en parcelas con pendiente y aplicar Trichoderma preventivo." else "Aprovechar la ventana térmica (${format1(minTempC)}–${format1(maxTempC)} °C) para fertilización orgánica."}",
                "Hortalizas y Frutales: ${if (windKmh >= 18.0) "Asperjar temprano antes de que suba el viento de valle." else "Realizar riego por goteo o surco en la mañana para secar follaje antes de la noche."}"
            )
            PisoEcologico.LLANO_CHACO -> listOf(
                "Soya, Maíz y Arroz: ${if (precipitationMm >= 5.0) "Evitar ingreso de maquinaria en suelos saturados para no compactar el terreno." else "Monitorear humedad foliar (${humidityPct}% HR) por royas y gusano cogollero."}",
                "Caña, Yuca y Cítricos: ${if (maxTempC >= 32.0) "Priorizar cobertura de rastrojo para conservar humedad ante radiación intensa." else "Condiciones aptas para aplicación de biofertilizantes foliares al amanecer."}"
            )
        }

        val headline = when (risk) {
            UrgencyLevel.ALTO -> "Atención prioritaria en $provinciaNombre (${piso.displayName})"
            UrgencyLevel.MEDIO -> "Precaución agronómica en $provinciaNombre"
            UrgencyLevel.BAJO -> "Condiciones estables en $provinciaNombre"
        }

        return ClimateAnalysis(
            risk = risk,
            headline = headline,
            alerts = alerts,
            recommendations = recommendations
        )
    }

    private fun format1(v: Double): String = String.format(Locale.US, "%.1f", v)
    private fun format0(v: Double): String = String.format(Locale.US, "%.0f", v)

    companion object {
        fun defaultHttpGet(urlString: String): String {
            val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12_000
                readTimeout = 12_000
                setRequestProperty("Accept", "application/json")
            }
            return try {
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code !in 200..299) {
                    throw IOException("Open-Meteo respondió HTTP $code")
                }
                body
            } finally {
                connection.disconnect()
            }
        }
    }
}
