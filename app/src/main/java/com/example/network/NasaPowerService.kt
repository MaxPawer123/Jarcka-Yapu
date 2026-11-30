package com.example.network

import com.example.model.AgriculturalLocation
import com.example.model.MoistureTrend
import com.example.model.NasaPowerAgroSeries
import com.example.model.NasaPowerDailyPoint
import com.example.model.NasaPowerPeriod
import com.example.model.SoilParameterSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

class NasaPowerException(
    message: String,
    val httpCode: Int? = null,
    cause: Throwable? = null
) : IOException(message, cause)

class NasaPowerService(
    private val api: NasaPowerApi = createDefaultApi(),
    private val clock: () -> Long = { System.currentTimeMillis() }
) {

    suspend fun fetchHistoricalSeries(
        location: AgriculturalLocation,
        period: NasaPowerPeriod
    ): NasaPowerAgroSeries = withContext(Dispatchers.IO) {
        validateCoordinates(location.latitude, location.longitude)

        // Solicitamos una ventana con margen adicional al inicio para compensar el retardo de
        // publicación satelital de NASA POWER (habitualmente 2 a 6 días), sin inventar datos.
        val (startDate, endDate) = computeHistoricalWindow(period.days, clock())

        val response = try {
            api.getDailyPoint(
                latitude = location.latitude,
                longitude = location.longitude,
                start = startDate,
                end = endDate,
                community = NasaPowerApi.COMMUNITY_AG,
                format = NasaPowerApi.FORMAT_JSON,
                timeStandard = NasaPowerApi.TIME_STANDARD_LST
            )
        } catch (io: IOException) {
            throw NasaPowerException(
                "No se pudo conectar con NASA POWER: ${io.localizedMessage ?: "verifica tu conexión a internet"}.",
                cause = io
            )
        } catch (e: Exception) {
            throw NasaPowerException(
                "Error inesperado consultando NASA POWER: ${e.localizedMessage ?: "error de red"}.",
                cause = e
            )
        }

        if (!response.isSuccessful) {
            val errorDetail = parseErrorBody(response.errorBody()?.string())
                ?: "código HTTP ${response.code()}"
            throw NasaPowerException(
                message = "NASA POWER respondió con error ($errorDetail).",
                httpCode = response.code()
            )
        }

        val dto = response.body()
            ?: throw NasaPowerException("NASA POWER devolvió una respuesta vacía.")

        mapDtoToDomain(
            dto = dto,
            location = location,
            period = period,
            requestedStartDate = startDate,
            requestedEndDate = endDate,
            fetchedAtMillis = clock()
        )
    }

    fun mapDtoToDomain(
        dto: NasaPowerResponseDto,
        location: AgriculturalLocation,
        period: NasaPowerPeriod,
        requestedStartDate: String = dto.header?.start.orEmpty(),
        requestedEndDate: String = dto.header?.end.orEmpty(),
        fetchedAtMillis: Long = clock()
    ): NasaPowerAgroSeries {
        val parameterMap = dto.properties?.parameter
            ?: throw NasaPowerException("La respuesta de NASA POWER no contiene 'properties.parameter'.")

        val fillValue = dto.header?.fillValue ?: DEFAULT_FILL_VALUE
        val metadata = dto.parameters.orEmpty()

        val gwetTopSeries = parameterMap["GWETTOP"].orEmpty()
        val gwetRootSeries = parameterMap["GWETROOT"].orEmpty()
        val tsSeries = parameterMap["TS"].orEmpty()
        val solarSeries = parameterMap["ALLSKY_SFC_SW_DWN"].orEmpty()
        val precipSeries = parameterMap["PRECTOTCORR"].orEmpty()
        val t2mSeries = parameterMap["T2M"].orEmpty()
        val rh2mSeries = parameterMap["RH2M"].orEmpty()

        val allDateKeys = linkedSetOf<String>().apply {
            addAll(gwetTopSeries.keys)
            addAll(gwetRootSeries.keys)
            addAll(tsSeries.keys)
            addAll(solarSeries.keys)
            addAll(precipSeries.keys)
            addAll(t2mSeries.keys)
            addAll(rh2mSeries.keys)
        }.sorted()

        if (allDateKeys.isEmpty()) {
            throw NasaPowerException("NASA POWER no devolvió fechas en la serie solicitada.")
        }

        val solarRawUnits = metadata["ALLSKY_SFC_SW_DWN"]?.units?.takeIf { it.isNotBlank() }
            ?: "MJ/m^2/day"
        val gwetTopUnits = metadata["GWETTOP"]?.units?.takeIf { it.isNotBlank() } ?: "dimensionless"
        val gwetRootUnits = metadata["GWETROOT"]?.units?.takeIf { it.isNotBlank() } ?: "dimensionless"
        val tsUnits = metadata["TS"]?.units?.takeIf { it.isNotBlank() } ?: "C"
        val precipUnits = metadata["PRECTOTCORR"]?.units?.takeIf { it.isNotBlank() } ?: "mm/day"
        val t2mUnits = metadata["T2M"]?.units?.takeIf { it.isNotBlank() } ?: "C"
        val rh2mUnits = metadata["RH2M"]?.units?.takeIf { it.isNotBlank() } ?: "%"

        val allPoints = allDateKeys.map { rawKey ->
            val gwetTop = validOrNull(gwetTopSeries[rawKey], fillValue)?.coerceIn(0.0, 1.0)
            val gwetRoot = validOrNull(gwetRootSeries[rawKey], fillValue)?.coerceIn(0.0, 1.0)
            val ts = validOrNull(tsSeries[rawKey], fillValue)
            val t2m = validOrNull(t2mSeries[rawKey], fillValue)
            val rh2m = validOrNull(rh2mSeries[rawKey], fillValue)?.coerceIn(0.0, 100.0)
            val solarRaw = validOrNull(solarSeries[rawKey], fillValue)?.coerceAtLeast(0.0)
            val solarKwh = solarRaw?.let { convertSolarToKwh(it, solarRawUnits) }
            val precip = validOrNull(precipSeries[rawKey], fillValue)?.coerceAtLeast(0.0)

            NasaPowerDailyPoint(
                dateIso = formatIsoDate(rawKey),
                dateLabel = formatShortDateLabel(rawKey),
                gwetTopRatio = gwetTop,
                gwetRootRatio = gwetRoot,
                surfaceTempC = ts,
                airTemp2mC = t2m,
                relativeHumidity2mPct = rh2m,
                solarRadiationRaw = solarRaw,
                solarRadiationKwh = solarKwh,
                precipitationMm = precip
            )
        }

        // Recortamos al día más reciente con al menos 1 parámetro válido (respetando el retardo de publicación)
        // y mantenemos los últimos period.days días hasta esa fecha publicada.
        val lastValidIndex = allPoints.indexOfLast { point ->
            point.gwetTopRatio != null ||
                point.gwetRootRatio != null ||
                point.surfaceTempC != null ||
                point.airTemp2mC != null ||
                point.solarRadiationKwh != null ||
                point.precipitationMm != null ||
                point.relativeHumidity2mPct != null
        }

        if (lastValidIndex < 0) {
            throw NasaPowerException(
                "NASA POWER solo devolvió valores faltantes (fill_value=$fillValue) para la ventana consultada."
            )
        }

        val pointsUpToPublished = allPoints.subList(0, lastValidIndex + 1)
        val periodPoints = pointsUpToPublished.takeLast(period.days)
        val validDaysCount = periodPoints.count {
            it.gwetTopRatio != null || it.gwetRootRatio != null || it.surfaceTempC != null ||
                it.solarRadiationKwh != null || it.precipitationMm != null || it.airTemp2mC != null
        }
        val missingDaysCount = periodPoints.size - validDaysCount

        val gwetTopSummary = summarizeParameter(
            code = "GWETTOP",
            displayName = "Humedad superficial relativa (0–5 cm)",
            units = "% saturación ($gwetTopUnits)",
            points = periodPoints,
            extractor = { it.gwetTopPercent }
        )
        val gwetRootSummary = summarizeParameter(
            code = "GWETROOT",
            displayName = "Humedad relativa zona radicular (0–100 cm)",
            units = "% saturación ($gwetRootUnits)",
            points = periodPoints,
            extractor = { it.gwetRootPercent }
        )
        val tsSummary = summarizeParameter(
            code = "TS",
            displayName = "Temperatura superficial del terreno",
            units = tsUnits,
            points = periodPoints,
            extractor = { it.surfaceTempC }
        )
        val t2mSummary = summarizeParameter(
            code = "T2M",
            displayName = "Temperatura del aire a 2 m",
            units = t2mUnits,
            points = periodPoints,
            extractor = { it.airTemp2mC }
        )
        val rh2mSummary = summarizeParameter(
            code = "RH2M",
            displayName = "Humedad relativa del aire a 2 m",
            units = rh2mUnits,
            points = periodPoints,
            extractor = { it.relativeHumidity2mPct }
        )
        val solarSummary = summarizeParameter(
            code = "ALLSKY_SFC_SW_DWN",
            displayName = "Radiación solar diaria",
            units = if (solarRawUnits.contains("MJ", ignoreCase = true)) {
                "kWh/m²/día (desde $solarRawUnits)"
            } else {
                solarRawUnits
            },
            points = periodPoints,
            extractor = { it.solarRadiationKwh }
        )
        val precipSummary = summarizeParameter(
            code = "PRECTOTCORR",
            displayName = "Precipitación histórica corregida",
            units = precipUnits,
            points = periodPoints,
            extractor = { it.precipitationMm },
            computeAccumulated = true
        )

        val latestPublishedDate = listOfNotNull(
            gwetTopSummary.latestDateIso,
            gwetRootSummary.latestDateIso,
            tsSummary.latestDateIso,
            precipSummary.latestDateIso,
            solarSummary.latestDateIso,
            t2mSummary.latestDateIso
        ).maxOrNull() ?: periodPoints.last().dateIso

        val responseCoords = dto.geometry?.coordinates
        val respLon = responseCoords?.getOrNull(0) ?: location.longitude
        val respLat = responseCoords?.getOrNull(1) ?: location.latitude

        val trend = computeMoistureTrend(periodPoints)

        return NasaPowerAgroSeries(
            cellPeriodKey = NasaPowerAgroSeries.buildCellPeriodKey(
                latitude = location.latitude,
                longitude = location.longitude,
                periodDays = period.days
            ),
            locationId = location.id,
            departmentName = location.departmentName,
            provinceName = location.provinceName,
            municipalityName = location.municipalityName,
            communityName = location.communityName,
            parcelaName = location.parcelaName,
            ecologicalRegion = location.ecologicalRegion,
            queriedLatitude = location.latitude,
            queriedLongitude = location.longitude,
            responseLatitude = respLat,
            responseLongitude = respLon,
            periodDays = period.days,
            community = NasaPowerApi.COMMUNITY_AG,
            timeStandard = dto.header?.timeStandard?.takeIf { it.isNotBlank() }
                ?: NasaPowerApi.TIME_STANDARD_LST,
            fetchedAtMillis = fetchedAtMillis,
            latestObservationDateIso = latestPublishedDate,
            requestStartDate = requestedStartDate.ifBlank { periodPoints.first().dateIso },
            requestEndDate = requestedEndDate.ifBlank { periodPoints.last().dateIso },
            fillValueUsed = fillValue,
            dailyPoints = periodPoints,
            gwetTopSummary = gwetTopSummary,
            gwetRootSummary = gwetRootSummary,
            surfaceTempSummary = tsSummary,
            airTemp2mSummary = t2mSummary,
            relativeHumidity2mSummary = rh2mSummary,
            solarRadiationSummary = solarSummary,
            precipitationSummary = precipSummary,
            moistureTrend = trend,
            validDaysCount = validDaysCount,
            missingDaysCount = missingDaysCount
        )
    }

    private fun summarizeParameter(
        code: String,
        displayName: String,
        units: String,
        points: List<NasaPowerDailyPoint>,
        extractor: (NasaPowerDailyPoint) -> Double?,
        computeAccumulated: Boolean = false
    ): SoilParameterSummary {
        val validEntries = points.mapNotNull { point ->
            extractor(point)?.let { value -> point.dateIso to value }
        }
        val missingCount = points.size - validEntries.size
        if (validEntries.isEmpty()) {
            return SoilParameterSummary(
                parameterCode = code,
                displayName = displayName,
                units = units,
                latestValue = null,
                latestDateIso = null,
                averageValue = null,
                minValue = null,
                maxValue = null,
                accumulatedValue = null,
                validCount = 0,
                missingCount = missingCount
            )
        }
        val values = validEntries.map { it.second }
        val latest = validEntries.last()
        return SoilParameterSummary(
            parameterCode = code,
            displayName = displayName,
            units = units,
            latestValue = latest.second,
            latestDateIso = latest.first,
            averageValue = values.average(),
            minValue = values.minOrNull(),
            maxValue = values.maxOrNull(),
            accumulatedValue = if (computeAccumulated) values.sum() else null,
            validCount = validEntries.size,
            missingCount = missingCount
        )
    }

    private fun computeMoistureTrend(points: List<NasaPowerDailyPoint>): MoistureTrend {
        val validMoistures = points.mapNotNull { it.gwetTopPercent ?: it.gwetRootPercent }
        if (validMoistures.size < 4) return MoistureTrend.DATOS_INSUFICIENTES
        val split = validMoistures.size / 2
        val firstHalfAvg = validMoistures.subList(0, split).average()
        val secondHalfAvg = validMoistures.subList(split, validMoistures.size).average()
        val delta = secondHalfAvg - firstHalfAvg
        return when {
            delta >= 4.0 -> MoistureTrend.SUBIENDO
            delta <= -4.0 -> MoistureTrend.BAJANDO
            else -> MoistureTrend.ESTABLE
        }
    }

    private fun validOrNull(value: Double?, fillValue: Double): Double? {
        if (value == null || !value.isFinite()) return null
        if (abs(value - fillValue) < 1e-6) return null
        if (value <= -900.0) return null
        return value
    }

    private fun convertSolarToKwh(rawValue: Double, units: String): Double {
        return if (units.contains("MJ", ignoreCase = true)) {
            rawValue / 3.6
        } else {
            rawValue
        }
    }

    private fun parseErrorBody(errorJson: String?): String? {
        if (errorJson.isNullOrBlank()) return null
        return runCatching {
            val dto = OpenMeteoService.moshi.adapter(NasaPowerErrorDto::class.java).fromJson(errorJson)
            dto?.messages?.firstOrNull() ?: dto?.message ?: dto?.detail
        }.getOrNull()
    }

    private fun validateCoordinates(latitude: Double, longitude: Double) {
        if (latitude.isNaN() || longitude.isNaN() ||
            latitude !in -90.0..90.0 || longitude !in -180.0..180.0
        ) {
            throw NasaPowerException(
                "Coordenadas inválidas para consultar NASA POWER (lat=$latitude, lon=$longitude)."
            )
        }
    }

    companion object {
        const val DEFAULT_FILL_VALUE = -999.0
        private const val PUBLICATION_LAG_BUFFER_DAYS = 7

        fun createDefaultApi(
            baseUrl: String = NasaPowerApi.BASE_URL,
            client: OkHttpClient = OpenMeteoService.createDefaultClient()
        ): NasaPowerApi {
            return Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(OpenMeteoService.moshi))
                .build()
                .create(NasaPowerApi::class.java)
        }

        fun computeHistoricalWindow(periodDays: Int, nowMillis: Long = System.currentTimeMillis()): Pair<String, String> {
            val utc = TimeZone.getTimeZone("UTC")
            val fmt = SimpleDateFormat("yyyyMMdd", Locale.US).apply { timeZone = utc }

            val endCal = Calendar.getInstance(utc).apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, -1) // ayer UTC para evitar pedir día futuro respecto al archivo
            }
            val startCal = Calendar.getInstance(utc).apply {
                timeInMillis = endCal.timeInMillis
                add(Calendar.DAY_OF_YEAR, -(periodDays + PUBLICATION_LAG_BUFFER_DAYS - 1))
            }
            return fmt.format(startCal.time) to fmt.format(endCal.time)
        }

        private fun formatIsoDate(rawKey: String): String {
            return if (rawKey.length == 8 && rawKey.all { it.isDigit() }) {
                "${rawKey.substring(0, 4)}-${rawKey.substring(4, 6)}-${rawKey.substring(6, 8)}"
            } else {
                rawKey
            }
        }

        private fun formatShortDateLabel(rawKey: String): String {
            return if (rawKey.length == 8 && rawKey.all { it.isDigit() }) {
                "${rawKey.substring(6, 8)}/${rawKey.substring(4, 6)}"
            } else {
                rawKey
            }
        }
    }
}
