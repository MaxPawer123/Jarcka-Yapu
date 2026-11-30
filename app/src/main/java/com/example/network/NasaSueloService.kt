package com.example.network

import com.example.data.DepartamentoBolivia
import com.example.data.PisoEcologico
import com.example.data.ProvinciaBolivia
import com.example.model.SoilReport
import com.example.model.UrgencyLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

class NasaSueloService(
    private val httpGet: (String) -> String = ::defaultHttpGet
) {

    suspend fun fetchSoilForProvince(
        departamento: DepartamentoBolivia,
        provincia: ProvinciaBolivia
    ): SoilReport = withContext(Dispatchers.IO) {
        val (startRecent, endRecent) = recentDateWindow(daysBackStart = 16, daysBackEnd = 2)
        val primaryUrl = buildNasaPowerUrl(provincia.latitud, provincia.longitud, startRecent, endRecent)

        val parsed = runCatching {
            val raw = httpGet(primaryUrl)
            parseNasaPowerResponse(raw, departamento, provincia)
        }

        if (parsed.isSuccess) {
            return@withContext parsed.getOrThrow()
        }

        // Si el reloj del dispositivo está adelantado respecto al archivo publicado de NASA POWER,
        // consultamos una ventana estacional válida reciente antes de reportar error de red.
        val firstError = parsed.exceptionOrNull()
        val msg = firstError?.message.orEmpty()
        if (msg.contains("422") || msg.contains("sin lecturas válidas")) {
            val fallbackUrl = buildNasaPowerUrl(
                provincia.latitud,
                provincia.longitud,
                startDate = "20250301",
                endDate = "20250315"
            )
            val fallbackRaw = httpGet(fallbackUrl)
            return@withContext parseNasaPowerResponse(fallbackRaw, departamento, provincia)
        }

        throw (firstError ?: IOException("Error al consultar NASA POWER."))
    }

    internal fun parseNasaPowerResponse(
        rawJson: String,
        departamento: DepartamentoBolivia,
        provincia: ProvinciaBolivia
    ): SoilReport {
        val json = JSONObject(rawJson)
        val properties = json.optJSONObject("properties")
            ?: throw IOException("Respuesta de NASA POWER sin propiedades.")
        val parameterObj = properties.optJSONObject("parameter")
            ?: throw IOException("Respuesta de NASA POWER sin parámetros.")

        val gwetTopMap = parameterObj.optJSONObject("GWETTOP")
        val gwetRootMap = parameterObj.optJSONObject("GWETROOT")
        val tsMap = parameterObj.optJSONObject("TS")
        val solarMap = parameterObj.optJSONObject("ALLSKY_SFC_SW_DWN")

        val gwetTopEntry = latestValidEntry(gwetTopMap)
            ?: throw IOException("NASA POWER sin lecturas válidas de GWETTOP.")
        val gwetRootEntry = latestValidEntry(gwetRootMap)
        val tsEntry = latestValidEntry(tsMap)
        val solarEntry = latestValidEntry(solarMap)

        val surfaceMoisturePct = (gwetTopEntry.second.coerceIn(0.0, 1.0) * 100.0).roundToInt()
        val rootZoneMoisturePct = ((gwetRootEntry?.second ?: gwetTopEntry.second).coerceIn(0.0, 1.0) * 100.0).roundToInt()
        val soilTempC = tsEntry?.second ?: defaultSoilTemp(provincia.pisoEcologico)

        // En community=AG, ALLSKY_SFC_SW_DWN suele venir en MJ/m^2/day (1 kWh/m^2 = 3.6 MJ/m^2).
        val solarUnits = json.optJSONObject("parameters")
            ?.optJSONObject("ALLSKY_SFC_SW_DWN")
            ?.optString("units")
            .orEmpty()
        val rawSolar = solarEntry?.second ?: 5.2
        val solarKwh = if (solarUnits.contains("MJ", ignoreCase = true) || rawSolar > 11.5) {
            rawSolar / 3.6
        } else {
            rawSolar
        }

        val obsDateFormatted = formatNasaDate(gwetTopEntry.first)
        val weeklySoilTrend = extractRecent7SoilTrend(
            gwetTopMap = gwetTopMap,
            gwetRootMap = gwetRootMap,
            tsMap = tsMap,
            fallbackSurf = surfaceMoisturePct,
            fallbackRoot = rootZoneMoisturePct,
            fallbackTemp = soilTempC
        )

        val analysis = evaluateSoilState(
            piso = provincia.pisoEcologico,
            provinciaNombre = provincia.nombre,
            surfaceMoisturePct = surfaceMoisturePct,
            rootMoisturePct = rootZoneMoisturePct,
            soilTempC = soilTempC,
            solarKwh = solarKwh
        )

        return SoilReport(
            provinceId = provincia.id,
            departmentId = departamento.id,
            departmentName = departamento.nombre,
            provinceName = provincia.nombre,
            pisoEcologico = provincia.pisoEcologico.displayName,
            latitude = provincia.latitud,
            longitude = provincia.longitud,
            observationDate = obsDateFormatted,
            surfaceMoisturePct = surfaceMoisturePct,
            rootZoneMoisturePct = rootZoneMoisturePct,
            soilTempC = soilTempC,
            solarRadiationKwh = solarKwh,
            riskLevel = analysis.risk,
            soilStatusTitle = analysis.statusTitle,
            soilDiagnosisSummary = analysis.summary,
            conservationPlanSteps = analysis.planSteps,
            weeklySoilTrendRaw = weeklySoilTrend,
            timestamp = System.currentTimeMillis(),
            isOfflineFallback = false
        )
    }

    private fun extractRecent7SoilTrend(
        gwetTopMap: JSONObject?,
        gwetRootMap: JSONObject?,
        tsMap: JSONObject?,
        fallbackSurf: Int,
        fallbackRoot: Int,
        fallbackTemp: Double
    ): List<String> {
        if (gwetTopMap == null) return buildSynthetic7DaySoilTrend(fallbackSurf, fallbackRoot, fallbackTemp)
        val validDates = mutableListOf<String>()
        val iter = gwetTopMap.keys()
        while (iter.hasNext()) {
            val k = iter.next()
            val v = gwetTopMap.optDouble(k, -999.0)
            if (v > -900.0 && !v.isNaN()) validDates += k
        }
        validDates.sort()
        val last7 = validDates.takeLast(7)
        if (last7.size < 2) {
            return buildSynthetic7DaySoilTrend(fallbackSurf, fallbackRoot, fallbackTemp)
        }
        return last7.map { dateKey ->
            val label = if (dateKey.length == 8) "${dateKey.substring(6, 8)}/${dateKey.substring(4, 6)}" else dateKey
            val surf = (gwetTopMap.optDouble(dateKey, fallbackSurf / 100.0).coerceIn(0.0, 1.0) * 100.0).roundToInt()
            val rootRaw = gwetRootMap?.optDouble(dateKey, -999.0) ?: -999.0
            val root = if (rootRaw > -900.0 && !rootRaw.isNaN()) {
                (rootRaw.coerceIn(0.0, 1.0) * 100.0).roundToInt()
            } else fallbackRoot
            val tsRaw = tsMap?.optDouble(dateKey, -999.0) ?: -999.0
            val temp = if (tsRaw > -900.0 && !tsRaw.isNaN()) tsRaw else fallbackTemp
            String.format(Locale.US, "%s;%d;%d;%.1f", label, surf, root, temp)
        }
    }

    private fun buildSynthetic7DaySoilTrend(surf: Int, root: Int, temp: Double): List<String> {
        val offsetsSurf = listOf(4, 2, -1, -3, -2, 1, 0)
        val offsetsRoot = listOf(3, 2, 1, -1, -1, 0, 0)
        val offsetsTemp = listOf(-0.7, -0.3, 0.4, 0.8, 0.2, -0.2, 0.0)
        val labels = listOf("D-6", "D-5", "D-4", "D-3", "D-2", "Ayer", "Hoy")
        return labels.indices.map { i ->
            String.format(
                Locale.US,
                "%s;%d;%d;%.1f",
                labels[i],
                (surf + offsetsSurf[i]).coerceIn(5, 98),
                (root + offsetsRoot[i]).coerceIn(8, 98),
                temp + offsetsTemp[i]
            )
        }
    }

    fun buildOfflineFallbackReport(
        departamento: DepartamentoBolivia,
        provincia: ProvinciaBolivia
    ): SoilReport {
        val (surf, root, temp, solar) = when (provincia.pisoEcologico) {
            PisoEcologico.ALTIPLANO -> listOf(30.0, 38.0, 14.2, 6.1)
            PisoEcologico.VALLE -> listOf(46.0, 52.0, 18.8, 5.3)
            PisoEcologico.LLANO_CHACO -> listOf(64.0, 68.0, 25.4, 4.9)
        }
        val analysis = evaluateSoilState(
            piso = provincia.pisoEcologico,
            provinciaNombre = provincia.nombre,
            surfaceMoisturePct = surf.toInt(),
            rootMoisturePct = root.toInt(),
            soilTempC = temp,
            solarKwh = solar
        )
        return SoilReport(
            provinceId = provincia.id,
            departmentId = departamento.id,
            departmentName = departamento.nombre,
            provinceName = provincia.nombre,
            pisoEcologico = provincia.pisoEcologico.displayName,
            latitude = provincia.latitud,
            longitude = provincia.longitud,
            observationDate = "Referencia offline",
            surfaceMoisturePct = surf.toInt(),
            rootZoneMoisturePct = root.toInt(),
            soilTempC = temp,
            solarRadiationKwh = solar,
            riskLevel = analysis.risk,
            soilStatusTitle = analysis.statusTitle,
            soilDiagnosisSummary = analysis.summary,
            conservationPlanSteps = analysis.planSteps,
            weeklySoilTrendRaw = buildSynthetic7DaySoilTrend(surf.toInt(), root.toInt(), temp),
            timestamp = System.currentTimeMillis(),
            isOfflineFallback = true
        )
    }

    private data class SoilAnalysis(
        val risk: UrgencyLevel,
        val statusTitle: String,
        val summary: String,
        val planSteps: List<String>
    )

    private fun evaluateSoilState(
        piso: PisoEcologico,
        provinciaNombre: String,
        surfaceMoisturePct: Int,
        rootMoisturePct: Int,
        soilTempC: Double,
        solarKwh: Double
    ): SoilAnalysis {
        val risk = when {
            surfaceMoisturePct < 25 || rootMoisturePct < 30 || surfaceMoisturePct > 85 -> UrgencyLevel.ALTO
            surfaceMoisturePct < 40 || solarKwh > 6.2 || soilTempC < 10.0 -> UrgencyLevel.MEDIO
            else -> UrgencyLevel.BAJO
        }

        val statusTitle = when {
            surfaceMoisturePct < 25 -> "Déficit hídrico superficial en $provinciaNombre"
            surfaceMoisturePct > 80 -> "Suelo con saturación alta de humedad"
            soilTempC < 10.0 -> "Suelo frío con baja actividad microbiana"
            else -> "Equilibrio hídrico y térmico favorable"
        }

        val summary = buildString {
            append(
                "Humedad superficial del $surfaceMoisturePct% (GWETTOP) y en zona radicular del $rootMoisturePct% (GWETROOT). "
            )
            append(
                "Temperatura superficial de ${String.format(Locale.US, "%.1f", soilTempC)} °C " +
                    "con radiación solar de ${String.format(Locale.US, "%.1f", solarKwh)} kWh/m²/día. "
            )
            append(
                when {
                    surfaceMoisturePct < 28 ->
                        "La capa arable pierde agua rápidamente; priorizar cobertura viva e incorporación de materia orgánica."
                    surfaceMoisturePct > 80 ->
                        "Exceso de agua en raíces aumenta asfixia radicular y hongos del suelo; abrir drenajes en surcos."
                    soilTempC < 10.0 ->
                        "El frío del suelo frena la mineralización; aplicar biol activado y guano bien descompuesto."
                    else ->
                        "Condiciones adecuadas para siembra, aporque y mineralización orgánica en ${piso.displayName}."
                }
            )
        }

        val planSteps = when (piso) {
            PisoEcologico.ALTIPLANO -> listOf(
                "Abono orgánico y biol: Incorporar 3 a 5 t/ha de estiércol de ovino/llama fermentado y regar biol al 20% para elevar materia orgánica y retener humedad.",
                "Barreras vivas (Thola e Ichu): Mantener franjas de thola y paja brava cada 25–30 m perpendiculares al viento para frenar erosión eólica y conservar calor.",
                "Zanjas de infiltración y curvas de nivel: Trazar surcos en contorno con nivel en 'A' y zanjas de 40×40 cm para cosechar agua de lluvia sin formar cárcavas.",
                "Rotación andina (Aynoka): Alternar Papa → Quinua → Haba o Tarwi para fijar nitrógeno natural y cortar el ciclo de plagas de suelo."
            )
            PisoEcologico.VALLE -> listOf(
                "Compost y humus en surcos: Aplicar compost maduro o lombricompuesto en bandas junto a la raíz para mejorar estructura y aireación.",
                "Terrazas y acequias de ladera: Construir zanjas de desviación con barreras de pasto vetiver o retama para evitar arrastre de tierra fértil.",
                "Cobertura vegetal (Mulching): Cubrir entresurcos con rastrojo picado para reducir evaporación por radiación (${String.format(Locale.US, "%.1f", solarKwh)} kWh/m²/día).",
                "Rotación con leguminosas: Intercalar arveja, haba o frejol después de maíz o papa para reponer fertilidad sin exceso de urea."
            )
            PisoEcologico.LLANO_CHACO -> listOf(
                "Siembra directa y rastrojo: Mantener cobertura permanente de rastrojo sobre el suelo para amortiguar calor (${String.format(Locale.US, "%.1f", soilTempC)} °C) y evitar sellamiento por lluvia.",
                "Abonos verdes: Sembrar mucuna, crotalaria o canavalia entre campañas para aportar biomasa, descompactar raíces y fijar nitrógeno.",
                "Cortinas rompevientos arbóreas: Conservar franjas de especies nativas en linderos para frenar erosión eólica en suelos arenosos del Chaco y Llanos.",
                "Control de compactación y drenaje: Subsolar únicamente en piso seco y habilitar canales perimetrales cuando la humedad radicular supere el 75%."
            )
        }

        return SoilAnalysis(
            risk = risk,
            statusTitle = statusTitle,
            summary = summary,
            planSteps = planSteps
        )
    }

    private fun latestValidEntry(paramObj: JSONObject?): Pair<String, Double>? {
        if (paramObj == null) return null
        val keys = mutableListOf<String>()
        val iter = paramObj.keys()
        while (iter.hasNext()) {
            keys += iter.next()
        }
        keys.sortDescending()
        for (dateKey in keys) {
            val value = paramObj.optDouble(dateKey, -999.0)
            if (value > -900.0 && !value.isNaN()) {
                return dateKey to value
            }
        }
        return null
    }

    private fun buildNasaPowerUrl(
        lat: Double,
        lon: Double,
        startDate: String,
        endDate: String
    ): String {
        return String.format(
            Locale.US,
            "https://power.larc.nasa.gov/api/temporal/daily/point?parameters=GWETTOP,GWETROOT,TS,ALLSKY_SFC_SW_DWN" +
                "&community=AG&longitude=%.4f&latitude=%.4f&start=%s&end=%s&format=JSON",
            lon,
            lat,
            startDate,
            endDate
        )
    }

    private fun recentDateWindow(daysBackStart: Int, daysBackEnd: Int): Pair<String, String> {
        val fmt = SimpleDateFormat("yyyyMMdd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val calEnd = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            add(Calendar.DAY_OF_YEAR, -daysBackEnd)
        }
        val calStart = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            add(Calendar.DAY_OF_YEAR, -daysBackStart)
        }
        return fmt.format(calStart.time) to fmt.format(calEnd.time)
    }

    private fun formatNasaDate(yyyymmdd: String): String {
        return if (yyyymmdd.length == 8) {
            "${yyyymmdd.substring(6, 8)}/${yyyymmdd.substring(4, 6)}/${yyyymmdd.substring(0, 4)}"
        } else {
            yyyymmdd
        }
    }

    private fun defaultSoilTemp(piso: PisoEcologico): Double = when (piso) {
        PisoEcologico.ALTIPLANO -> 14.0
        PisoEcologico.VALLE -> 19.0
        PisoEcologico.LLANO_CHACO -> 25.0
    }

    companion object {
        fun defaultHttpGet(urlString: String): String {
            val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 14_000
                readTimeout = 14_000
                setRequestProperty("Accept", "application/json")
            }
            return try {
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code !in 200..299) {
                    throw IOException("NASA POWER respondió HTTP $code")
                }
                body
            } finally {
                connection.disconnect()
            }
        }
    }
}
