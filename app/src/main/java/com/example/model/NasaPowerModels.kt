package com.example.model

enum class NasaPowerPeriod(
    val days: Int,
    val label: String,
    val shortLabel: String
) {
    DAYS_7(7, "Últimos 7 días", "7 días"),
    DAYS_30(30, "Últimos 30 días", "30 días"),
    DAYS_90(90, "Últimos 90 días", "90 días")
}

enum class MoistureTrend(
    val label: String,
    val detail: String
) {
    SUBIENDO("Tendencia ascendente", "La humedad relativa del suelo viene aumentando en la ventana reciente."),
    ESTABLE("Tendencia estable", "La humedad relativa del suelo se mantiene sin cambios bruscos."),
    BAJANDO("Tendencia descendente", "La humedad relativa del suelo muestra pérdida progresiva; vigilar cobertura."),
    DATOS_INSUFICIENTES("Datos insuficientes", "No hay suficientes días válidos consecutivos para estimar tendencia.")
}

data class SoilParameterSummary(
    val parameterCode: String,
    val displayName: String,
    val units: String,
    val latestValue: Double?,
    val latestDateIso: String?,
    val averageValue: Double?,
    val minValue: Double?,
    val maxValue: Double?,
    val accumulatedValue: Double? = null,
    val validCount: Int = 0,
    val missingCount: Int = 0
)

data class NasaPowerDailyPoint(
    val dateIso: String,
    val dateLabel: String,
    val gwetTopRatio: Double?,
    val gwetRootRatio: Double?,
    val surfaceTempC: Double?,
    val airTemp2mC: Double?,
    val relativeHumidity2mPct: Double?,
    val solarRadiationRaw: Double?,
    val solarRadiationKwh: Double?,
    val precipitationMm: Double?
) {
    val gwetTopPercent: Double?
        get() = gwetTopRatio?.let { (it.coerceIn(0.0, 1.0)) * 100.0 }

    val gwetRootPercent: Double?
        get() = gwetRootRatio?.let { (it.coerceIn(0.0, 1.0)) * 100.0 }
}

data class NasaPowerAgroSeries(
    val cellPeriodKey: String,
    val locationId: String,
    val departmentName: String,
    val provinceName: String,
    val municipalityName: String,
    val communityName: String,
    val parcelaName: String,
    val ecologicalRegion: String?,
    val queriedLatitude: Double,
    val queriedLongitude: Double,
    val responseLatitude: Double,
    val responseLongitude: Double,
    val periodDays: Int,
    val community: String = "AG",
    val timeStandard: String = "LST",
    val spatialResolutionNote: String =
        "Grilla regional NASA POWER: MERRA-2 0.5° × 0.625° (~55 km) para humedad/temperatura/lluvia y CERES 1.0° × 1.0° (~111 km) para radiación solar.",
    val fetchedAtMillis: Long,
    val latestObservationDateIso: String,
    val requestStartDate: String,
    val requestEndDate: String,
    val fillValueUsed: Double = -999.0,
    val dailyPoints: List<NasaPowerDailyPoint>,
    val gwetTopSummary: SoilParameterSummary,
    val gwetRootSummary: SoilParameterSummary,
    val surfaceTempSummary: SoilParameterSummary,
    val airTemp2mSummary: SoilParameterSummary,
    val relativeHumidity2mSummary: SoilParameterSummary,
    val solarRadiationSummary: SoilParameterSummary,
    val precipitationSummary: SoilParameterSummary,
    val moistureTrend: MoistureTrend,
    val validDaysCount: Int,
    val missingDaysCount: Int,
    val sourceName: String = "NASA POWER (Agroclimatology)",
    val scientificLimitationsNote: String =
        "Estimación satelital/reanalisis regional (no medición directa en parcela). No mide pH, nitrógeno, fósforo, potasio, salinidad, textura, materia orgánica ni fertilidad química, y no sustituye un análisis de suelo en laboratorio."
) {
    fun cacheAgeMinutes(nowMillis: Long = System.currentTimeMillis()): Long =
        ((nowMillis - fetchedAtMillis).coerceAtLeast(0L)) / 60_000L

    fun isStale(
        nowMillis: Long = System.currentTimeMillis(),
        maxCacheAgeMillis: Long = DEFAULT_CACHE_MAX_AGE_MILLIS
    ): Boolean = (nowMillis - fetchedAtMillis) > maxCacheAgeMillis

    companion object {
        const val DEFAULT_CACHE_MAX_AGE_MILLIS = 12L * 60L * 60L * 1000L

        fun buildCellPeriodKey(
            latitude: Double,
            longitude: Double,
            periodDays: Int
        ): String = String.format(
            java.util.Locale.US,
            "%.2f|%.2f|%d",
            latitude,
            longitude,
            periodDays
        )
    }
}

enum class SoilCropOption(val displayName: String) {
    GENERAL("Cultivo general"),
    PAPA("Papa"),
    QUINUA("Quinua"),
    MAIZ("Maíz"),
    HABA("Haba / Leguminosa"),
    ZANAHORIA("Zanahoria / Hortalizas"),
    CAFE_CITRICOS("Café / Frutales"),
    ARROZ_SOYA("Soya / Arroz / Forraje")
}

enum class PhenologicalStage(val displayName: String) {
    PREPARACION_SUELO("Preparación de terreno"),
    SIEMBRA_EMERGENCIA("Siembra y emergencia"),
    CRECIMIENTO_VEGETATIVO("Crecimiento vegetativo"),
    FLORACION_LLENADO("Floración / tuberización"),
    MADUREZ_COSECHA("Madurez y cosecha"),
    DESCANSO_ROTACION("Descanso / rotación")
}

enum class ParcelSlopeLevel(val displayName: String) {
    NO_ESPECIFICADA("Sin dato de pendiente"),
    PLANA_0_3("Plana (0% – 3%)"),
    SUAVE_3_12("Inclinación suave (3% – 12%)"),
    MODERADA_12_25("Ladera moderada (12% – 25%)"),
    FUERTE_MAS_25("Ladera fuerte (> 25%)")
}

data class SoilConsultationContext(
    val crop: SoilCropOption = SoilCropOption.GENERAL,
    val phenologicalStage: PhenologicalStage = PhenologicalStage.CRECIMIENTO_VEGETATIVO,
    val slopeLevel: ParcelSlopeLevel = ParcelSlopeLevel.NO_ESPECIFICADA,
    val farmerObservation: String = ""
)

enum class ConservationCategory(val badgeLabel: String) {
    COBERTURA_VEGETAL("Cobertura vegetal"),
    ROTACION_CULTIVOS("Rotación de cultivos"),
    CONSERVACION_HUMEDAD("Conservación de humedad"),
    MATERIA_ORGANICA("Materia orgánica"),
    EROSION_EOLICA_HIDRICA("Control de erosión"),
    BARRERAS_VIVAS("Barreras vivas"),
    CURVAS_NIVEL("Curvas de nivel"),
    ZANJAS_INFILTRACION("Zanjas de infiltración"),
    MANEJO_AGUA("Manejo eficiente del agua")
}

data class SoilConservationRecommendation(
    val category: ConservationCategory,
    val title: String,
    val rationale: String,
    val actionSteps: List<String>,
    val ecologicalAdaptation: String,
    val priority: UrgencyLevel
)

data class SoilDiagnosisReport(
    val riskLevel: UrgencyLevel,
    val headline: String,
    val ecologicalZoneLabel: String,
    val moistureInterpretation: String,
    val thermalSolarInterpretation: String,
    val rainBalanceInterpretation: String,
    val recommendations: List<SoilConservationRecommendation>,
    val scientificWarnings: List<String>
)

sealed interface SoilUiState {
    data object Loading : SoilUiState

    data class Success(
        val series: NasaPowerAgroSeries,
        val diagnosis: SoilDiagnosisReport,
        val cacheAgeMinutes: Long = 0L,
        val isRefreshing: Boolean = false
    ) : SoilUiState

    data class Cached(
        val series: NasaPowerAgroSeries,
        val diagnosis: SoilDiagnosisReport,
        val cacheAgeMinutes: Long,
        val isStale: Boolean,
        val isRefreshing: Boolean = false,
        val refreshErrorMessage: String? = null
    ) : SoilUiState

    data class Empty(
        val locationLabel: String,
        val periodLabel: String,
        val message: String,
        val cellPeriodKey: String = ""
    ) : SoilUiState

    data class Error(
        val message: String,
        val canRetry: Boolean = true,
        val locationLabel: String = "",
        val periodLabel: String = "",
        val cellPeriodKey: String = ""
    ) : SoilUiState
}
