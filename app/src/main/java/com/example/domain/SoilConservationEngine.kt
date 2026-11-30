package com.example.domain

import com.example.model.AgriculturalLocation
import com.example.model.ConservationCategory
import com.example.model.MoistureTrend
import com.example.model.NasaPowerAgroSeries
import com.example.model.ParcelSlopeLevel
import com.example.model.PhenologicalStage
import com.example.model.SoilConservationRecommendation
import com.example.model.SoilConsultationContext
import com.example.model.SoilCropOption
import com.example.model.SoilDiagnosisReport
import com.example.model.UrgencyLevel
import java.util.Locale

class SoilConservationEngine {

    enum class BolivianEcoZone(val displayName: String) {
        ALTIPLANO("Altiplano boliviano"),
        VALLES("Valles interandinos"),
        YUNGAS("Yungas y cabecera amazónica"),
        CHACO("Chaco boliviano"),
        AMAZONIA("Amazonía boliviana"),
        LLANOS("Llanos orientales")
    }

    fun evaluate(
        series: NasaPowerAgroSeries,
        location: AgriculturalLocation,
        context: SoilConsultationContext = SoilConsultationContext()
    ): SoilDiagnosisReport {
        val ecoZone = resolveBolivianEcoZone(location)
        val gwetTopLatest = series.gwetTopSummary.latestValue
        val gwetTopAvg = series.gwetTopSummary.averageValue
        val gwetRootLatest = series.gwetRootSummary.latestValue
        val gwetRootAvg = series.gwetRootSummary.averageValue
        val tsAvg = series.surfaceTempSummary.averageValue
        val tsLatest = series.surfaceTempSummary.latestValue
        val solarAvg = series.solarRadiationSummary.averageValue
        val rainTotal = series.precipitationSummary.accumulatedValue
        val periodDays = series.periodDays

        val effectiveMoisture = gwetTopLatest ?: gwetTopAvg
        val effectiveRoot = gwetRootLatest ?: gwetRootAvg

        val isVeryDry = (effectiveMoisture != null && effectiveMoisture < 26.0) ||
            (effectiveRoot != null && effectiveRoot < 30.0)
        val isDry = effectiveMoisture != null && effectiveMoisture < 38.0
        val isSaturated = (effectiveMoisture != null && effectiveMoisture > 78.0) ||
            (effectiveRoot != null && effectiveRoot > 80.0)
        val isColdSoil = tsLatest != null && tsLatest < 9.0
        val isHotSoil = tsAvg != null && tsAvg > 29.0
        val highSolar = solarAvg != null && solarAvg >= 5.8
        val heavyRain = rainTotal != null && rainTotal >= (periodDays * 4.5)
        val intenseSlope = context.slopeLevel == ParcelSlopeLevel.MODERADA_12_25 ||
            context.slopeLevel == ParcelSlopeLevel.FUERTE_MAS_25

        val obsLower = context.farmerObservation.lowercase(Locale.ROOT)
        val obsWindOrDust = obsLower.contains("viento") || obsLower.contains("polvo") || obsLower.contains("eólic")
        val obsRunoffOrErosion = obsLower.contains("erosi") || obsLower.contains("cárcava") ||
            obsLower.contains("arrastre") || obsLower.contains("escorrent")
        val obsWaterlogging = obsLower.contains("encharc") || obsLower.contains("inund") ||
            obsLower.contains("pantano") || obsLower.contains("agua estancada")
        val obsCrustOrCompaction = obsLower.contains("costra") || obsLower.contains("duro") ||
            obsLower.contains("compact") || obsLower.contains("grieta")

        val riskLevel = when {
            (isVeryDry && series.moistureTrend == MoistureTrend.BAJANDO) ||
                (isSaturated && heavyRain) ||
                (intenseSlope && (heavyRain || obsRunoffOrErosion)) ||
                obsWaterlogging -> UrgencyLevel.ALTO
            isVeryDry || isDry || isSaturated || isColdSoil || isHotSoil || intenseSlope ||
                obsWindOrDust || obsRunoffOrErosion || obsCrustOrCompaction -> UrgencyLevel.MEDIO
            else -> UrgencyLevel.BAJO
        }

        val headline = when {
            isSaturated || obsWaterlogging ->
                "Alta saturación relativa estimada: priorizar drenaje y control de escorrentía"
            isVeryDry ->
                "Baja humedad superficial relativa estimada: priorizar cobertura y conservación de agua"
            intenseSlope && (heavyRain || obsRunoffOrErosion) ->
                "Riesgo de erosión hídrica en ladera: reforzar curvas de nivel y barreras vivas"
            isColdSoil ->
                "Suelo frío superficial: proteger actividad biológica y materia orgánica"
            isHotSoil || (highSolar && isDry) ->
                "Alta radiación y evaporación superficial: proteger suelo con cobertura muerta o viva"
            else ->
                "Condición agroclimática regional moderada para manejo conservacionista (${ecoZone.displayName})"
        }

        val moistureInterpretation = buildString {
            if (gwetTopLatest != null && gwetRootLatest != null) {
                append(
                    String.format(
                        Locale.US,
                        "Humedad superficial relativa estimada (GWETTOP 0–5 cm): %.0f%% (promedio del período %.0f%%). ",
                        gwetTopLatest,
                        gwetTopAvg ?: gwetTopLatest
                    )
                )
                append(
                    String.format(
                        Locale.US,
                        "Zona radicular relativa estimada (GWETROOT 0–100 cm): %.0f%% (promedio %.0f%%). ",
                        gwetRootLatest,
                        gwetRootAvg ?: gwetRootLatest
                    )
                )
            } else {
                append("Algunos días no cuentan con lecturas completas de humedad relativa satelital. ")
            }
            append(series.moistureTrend.detail)
            append(" Nota: GWETTOP y GWETROOT expresan grado relativo de saturación (0–100%), no contenido volumétrico ni medición con sensor en parcela.")
        }

        val thermalSolarInterpretation = buildString {
            if (tsAvg != null) {
                append(
                    String.format(
                        Locale.US,
                        "Temperatura superficial media (TS): %.1f °C (mín %.1f °C / máx %.1f °C). ",
                        tsAvg,
                        series.surfaceTempSummary.minValue ?: tsAvg,
                        series.surfaceTempSummary.maxValue ?: tsAvg
                    )
                )
            } else {
                append("Sin suficientes lecturas válidas de temperatura superficial (TS). ")
            }
            if (solarAvg != null) {
                append(
                    String.format(
                        Locale.US,
                        "Radiación solar promedio: %.2f kWh/m²/día.",
                        solarAvg
                    )
                )
            }
        }

        val rainBalanceInterpretation = if (rainTotal != null) {
            String.format(
                Locale.US,
                "Precipitación acumulada estimada (PRECTOTCORR) en %d días: %.1f mm en %d días válidos.",
                series.periodDays,
                rainTotal,
                series.precipitationSummary.validCount
            )
        } else {
            "Sin registros válidos acumulados de PRECTOTCORR para el período."
        }

        val recommendations = buildRecommendations(
            ecoZone = ecoZone,
            context = context,
            isDry = isDry || isVeryDry,
            isSaturated = isSaturated || obsWaterlogging,
            isColdSoil = isColdSoil,
            isHotOrHighSolar = isHotSoil || highSolar,
            heavyRain = heavyRain,
            intenseSlope = intenseSlope,
            obsWindOrDust = obsWindOrDust,
            obsRunoffOrErosion = obsRunoffOrErosion,
            obsCrustOrCompaction = obsCrustOrCompaction
        )

        val warnings = listOf(
            "NASA POWER entrega estimaciones regionales de grilla (0.5°×0.625° MERRA-2 y 1°×1° CERES), no mediciones directas de tu parcela.",
            "Estos indicadores NO permiten determinar pH, nitrógeno (N), fósforo (P), potasio (K), salinidad, textura, materia orgánica ni fertilidad química.",
            "Ningún índice NDVI, MODIS o SMAP forma parte de esta consulta NASA POWER.",
            "Estas recomendaciones son orientativas y NO sustituyen un análisis físico-químico de suelo en laboratorio."
        )

        return SoilDiagnosisReport(
            riskLevel = riskLevel,
            headline = headline,
            ecologicalZoneLabel = ecoZone.displayName,
            moistureInterpretation = moistureInterpretation,
            thermalSolarInterpretation = thermalSolarInterpretation,
            rainBalanceInterpretation = rainBalanceInterpretation,
            recommendations = recommendations,
            scientificWarnings = warnings
        )
    }

    private fun buildRecommendations(
        ecoZone: BolivianEcoZone,
        context: SoilConsultationContext,
        isDry: Boolean,
        isSaturated: Boolean,
        isColdSoil: Boolean,
        isHotOrHighSolar: Boolean,
        heavyRain: Boolean,
        intenseSlope: Boolean,
        obsWindOrDust: Boolean,
        obsRunoffOrErosion: Boolean,
        obsCrustOrCompaction: Boolean
    ): List<SoilConservationRecommendation> {
        val list = mutableListOf<SoilConservationRecommendation>()
        val cropLabel = context.crop.displayName
        val stageLabel = context.phenologicalStage.displayName

        // 1. Cobertura vegetal y manejo de evaporación / radiación
        list += when (ecoZone) {
            BolivianEcoZone.ALTIPLANO -> SoilConservationRecommendation(
                category = ConservationCategory.COBERTURA_VEGETAL,
                title = "Cobertura vegetal con rastrojo y thola/ichu picado",
                rationale = if (isDry || isHotOrHighSolar) {
                    "La radiación alta del Altiplano acelera la evaporación en los primeros 5 cm (GWETTOP) durante $stageLabel en $cropLabel."
                } else {
                    "Proteger la superficie evita formación de costras y amortigua el enfriamiento nocturno del suelo."
                },
                actionSteps = listOf(
                    "Conservar rastrojo de cebada, avena o quinua entre surcos (30–40% de cobertura mínima).",
                    "Evitar quemar restos vegetales dentro de la parcela; picarlos e incorporarlos superficialmente.",
                    if (context.phenologicalStage == PhenologicalStage.SIEMBRA_EMERGENCIA) {
                        "Aplicar cobertura ligera para no impedir la emergencia de plántulas."
                    } else {
                        "Reforzar acolchado orgánico en entresurcos después del aporque."
                    }
                ),
                ecologicalAdaptation = "Altiplano (${ecoZone.displayName})",
                priority = if (isDry || isHotOrHighSolar || obsCrustOrCompaction) UrgencyLevel.ALTO else UrgencyLevel.MEDIO
            )
            BolivianEcoZone.VALLES -> SoilConservationRecommendation(
                category = ConservationCategory.COBERTURA_VEGETAL,
                title = "Acolchado vegetal (mulching) y cultivos de cobertura",
                rationale = "En valles interandinos, mantener cobertura reduce escorrentía por lluvias intensas y protege la humedad superficial en $cropLabel.",
                actionSteps = listOf(
                    "Distribuir rastrojo de maíz o chala picada en los callejones del cultivo.",
                    "Sembrar leguminosas de cobertura (vicia o avena asociada) en períodos de descanso.",
                    "Evitar dejar el suelo desnudo y finamente pulverizado antes de la época de lluvias."
                ),
                ecologicalAdaptation = "Valles interandinos",
                priority = if (isDry || isHotOrHighSolar) UrgencyLevel.ALTO else UrgencyLevel.MEDIO
            )
            BolivianEcoZone.YUNGAS -> SoilConservationRecommendation(
                category = ConservationCategory.COBERTURA_VEGETAL,
                title = "Cobertura viva bajo sombra y manejo de hojarasca",
                rationale = "Las lluvias frecuentes y pendientes de los Yungas exponen suelos descubiertos a lavado rápido de la capa superficial.",
                actionSteps = listOf(
                    "Mantener cobertura viva baja (maní forrajero / Arachis pintoi o deshierbe selectivo con machete sin raspar el suelo).",
                    "Conservar la capa de hojarasca alrededor de café, cítricos o cultivos de ladera.",
                    "Evitar uso reiterado de herbicidas totales que dejan el suelo desnudo."
                ),
                ecologicalAdaptation = "Yungas y cabecera amazónica",
                priority = UrgencyLevel.ALTO
            )
            BolivianEcoZone.CHACO -> SoilConservationRecommendation(
                category = ConservationCategory.COBERTURA_VEGETAL,
                title = "Rastrojo permanente y siembra con mínima remoción",
                rationale = "En el Chaco, la alta temperatura superficial y déficit estacional exigen frenar la pérdida de humedad y el encostramiento.",
                actionSteps = listOf(
                    "Mantener rastrojo de sorgo o maíz en superficie durante todo el período seco.",
                    "Reducir pasadas de rastra para no pulverizar ni deshidratar el perfil superficial.",
                    "Establecer franjas de cobertura seca antes de las primeras lluvias."
                ),
                ecologicalAdaptation = "Chaco boliviano",
                priority = if (isDry || isHotOrHighSolar) UrgencyLevel.ALTO else UrgencyLevel.MEDIO
            )
            BolivianEcoZone.AMAZONIA, BolivianEcoZone.LLANOS -> SoilConservationRecommendation(
                category = ConservationCategory.COBERTURA_VEGETAL,
                title = "Siembra directa con abonos verdes (mucuna / braquiaria)",
                rationale = "En Amazonía y llanos orientales, el impacto directo de lluvias tropicales sella la superficie y acelera la mineralización excesiva.",
                actionSteps = listOf(
                    "Mantener cobertura continua con rastrojo o abono verde entre campañas agrícolas.",
                    "Evitar quema de rastrojos; manejar cobertura con rolo o desbroce.",
                    "Proteger los primeros 5 cm del suelo del impacto directo de gota de lluvia y radiación."
                ),
                ecologicalAdaptation = ecoZone.displayName,
                priority = UrgencyLevel.MEDIO
            )
        }

        // 2. Manejo de erosión, barreras vivas, curvas de nivel y zanjas de infiltración
        if (intenseSlope || obsRunoffOrErosion || heavyRain || obsWindOrDust || ecoZone == BolivianEcoZone.ALTIPLANO || ecoZone == BolivianEcoZone.YUNGAS) {
            val erosionTitle = when (ecoZone) {
                BolivianEcoZone.ALTIPLANO -> "Barreras vivas de thola/ichu, curvas de nivel y zanjas de infiltración"
                BolivianEcoZone.CHACO, BolivianEcoZone.LLANOS -> "Cortinas rompevientos y surcos orientados contra viento y escorrentía"
                else -> "Curvas de nivel, barreras vivas y zanjas de desviación en ladera"
            }
            val slopeNote = if (context.slopeLevel != ParcelSlopeLevel.NO_ESPECIFICADA) {
                "Considerando pendiente '${context.slopeLevel.displayName}'"
            } else {
                "Para parcelas con viento o desnivel"
            }
            list += SoilConservationRecommendation(
                category = if (intenseSlope || obsRunoffOrErosion) ConservationCategory.CURVAS_NIVEL else ConservationCategory.BARRERAS_VIVAS,
                title = erosionTitle,
                rationale = "$slopeNote, combinar barreras vegetales con trazado transversal frena pérdida de suelo por viento y lluvia.",
                actionSteps = when (ecoZone) {
                    BolivianEcoZone.ALTIPLANO -> listOf(
                        "Instalar barreras vivas de thola (Parastrephia) o ichu cada 25–30 m perpendiculares al viento dominante.",
                        "Trazar surcos en contorno con nivel en 'A' en laderas con pendiente.",
                        "Construir zanjas de infiltración con tabiques internos cada 5 m para retener agua de lluvia y reducir cárcavas."
                    )
                    BolivianEcoZone.YUNGAS -> listOf(
                        "Plantar barreras vivas de pasto vetiver, piña o leucaena siguiendo curvas de nivel.",
                        "Habilitar acequias de ladera con desagüe empastado hacia zonas seguras.",
                        "Labrar siempre transversalmente a la pendiente, nunca en dirección a favor de la bajada."
                    )
                    else -> listOf(
                        "Conservar o plantar cortinas rompevientos nativas en linderos expuestos.",
                        "Trazar surcos y camellones siguiendo curvas de nivel en sectores inclinados.",
                        "Estabilizar cabeceras de drenaje o zanjas con pasto perenne para frenar arrastre."
                    )
                },
                ecologicalAdaptation = ecoZone.displayName,
                priority = if (intenseSlope || obsRunoffOrErosion || obsWindOrDust) UrgencyLevel.ALTO else UrgencyLevel.MEDIO
            )
        }

        // 3. Conservación de humedad y manejo eficiente del agua (incluyendo exceso / saturación)
        if (isSaturated) {
            list += SoilConservationRecommendation(
                category = ConservationCategory.MANEJO_AGUA,
                title = "Drenaje superficial y aireación de surcos ante saturación",
                rationale = "La humedad estimada es elevada (>78%) y puede favorecer asfixia radicular y enfermedades de suelo en $cropLabel.",
                actionSteps = listOf(
                    "Limpiar y abrir canales perimetrales o desagües en partes bajas de la parcela.",
                    "Evitar ingreso con maquinaria pesada o labranza con suelo saturado para no compactarlo.",
                    "Elevar ligeramente los camellones o realizar aporque de drenaje si la etapa ($stageLabel) lo permite."
                ),
                ecologicalAdaptation = ecoZone.displayName,
                priority = UrgencyLevel.ALTO
            )
        } else {
            list += SoilConservationRecommendation(
                category = ConservationCategory.CONSERVACION_HUMEDAD,
                title = "Manejo eficiente del agua y cosecha de humedad en parcela",
                rationale = if (isDry) {
                    "Con humedad relativa estimada reducida y reserva radicular limitada, conviene reducir pérdidas por evaporación y aprovechar mejor cada lluvia o riego."
                } else {
                    "Conservar la humedad en zona radicular protege el desarrollo de $cropLabel durante $stageLabel."
                },
                actionSteps = listOf(
                    if (ecoZone == BolivianEcoZone.ALTIPLANO || ecoZone == BolivianEcoZone.VALLES) {
                        "Programar riegos auxiliares al final de la tarde o madrugada para reducir evaporación."
                    } else {
                        "Priorizar riego localizado o por turnos evitando encharcamientos prolongados."
                    },
                    "Mantener zanjas de infiltración o micro-reservorios limpios antes de eventos de lluvia.",
                    "Verificar humedad física tomando un puñado de tierra a 10–15 cm antes de decidir riego o labranza."
                ),
                ecologicalAdaptation = ecoZone.displayName,
                priority = if (isDry) UrgencyLevel.ALTO else UrgencyLevel.BAJO
            )
        }

        // 4. Incorporación responsable de materia orgánica (sin afirmar valores químicos del suelo)
        list += SoilConservationRecommendation(
            category = ConservationCategory.MATERIA_ORGANICA,
            title = "Incorporación responsable de materia orgánica estabilizada",
            rationale = if (isColdSoil) {
                "Con temperatura superficial fría, la descomposición es lenta; usar únicamente abono bien compostado o fermentado para mejorar estructura sin quemar raíces."
            } else {
                "La materia orgánica madura mejora estructura, infiltración y capacidad de retención de agua sin sustituir un análisis de laboratorio."
            },
            actionSteps = listOf(
                when (ecoZone) {
                    BolivianEcoZone.ALTIPLANO -> "Usar estiércol de ovino/llama o compost bien fermentado (mínimo 60 días de maduración), nunca guano fresco directo al surco."
                    BolivianEcoZone.YUNGAS, BolivianEcoZone.AMAZONIA -> "Aplicar compost maduro de pulpa/rastrojos o bokashi estabilizado en corona o bandas junto al cultivo."
                    else -> "Incorporar compost, humus o abono verde picado en dosis moderadas previas a la siembra."
                },
                "Mezclar en la capa arable superficial sin voltear en exceso el subsuelo.",
                "Antes de corregir acidez, salinidad o fertilización NPK, realizar análisis de suelo en laboratorio agrícola."
            ),
            ecologicalAdaptation = ecoZone.displayName,
            priority = if (obsCrustOrCompaction || isColdSoil) UrgencyLevel.ALTO else UrgencyLevel.MEDIO
        )

        // 5. Rotación de cultivos orientada al sistema boliviano
        list += SoilConservationRecommendation(
            category = ConservationCategory.ROTACION_CULTIVOS,
            title = "Planificación de rotación de cultivos según piso ecológico",
            rationale = "Alternar familias botánicas reduce presión de plagas de suelo, diversifica profundidad de raíces y mejora la cobertura anual.",
            actionSteps = when (ecoZone) {
                BolivianEcoZone.ALTIPLANO -> listOf(
                    "Secuencia recomendada: Papa (con abono orgánico maduro) → Quinua → Haba, arveja o tarwi → Cebada/descanso con cobertura.",
                    "Evitar repetir papa o quinua en la misma parcela por campañas consecutivas."
                )
                BolivianEcoZone.VALLES -> listOf(
                    "Alternar cultivos exigentes (maíz, papa u hortalizas) con leguminosas (haba, arveja o frejol).",
                    "Incluir avena o pasto de corte en ciclos de descanso para recuperar estructura."
                )
                BolivianEcoZone.YUNGAS -> listOf(
                    "Combinar cultivos perennes con coberturas leguminosas y rotación de cultivos anuales en claros.",
                    "Mantener barreras y sombra diversificada para proteger el suelo entre ciclos."
                )
                else -> listOf(
                    "Rotar gramíneas (maíz, sorgo o arroz) con leguminosas (soya, frejol o mucuna) para alternar sistema radicular.",
                    "Evitar monocultivo continuo sin cultivo de cobertura o abono verde intermedio."
                )
            },
            ecologicalAdaptation = ecoZone.displayName,
            priority = UrgencyLevel.MEDIO
        )

        // 6. Atención específica a observaciones del agricultor si indicó compactación o costra
        if (obsCrustOrCompaction) {
            list += SoilConservationRecommendation(
                category = ConservationCategory.EROSION_EOLICA_HIDRICA,
                title = "Manejo de suelo encostrado o compactado (según tu observación)",
                rationale = "La observación reporta costra superficial, dureza o grietas; es clave recuperar porosidad sin pulverizar el suelo.",
                actionSteps = listOf(
                    "Evitar labranza cuando el suelo esté demasiado húmedo o completamente seco y duro.",
                    "Aflojar suavemente en la banda de raíces e incorporar cobertura picada o compost en superficie.",
                    "Si el problema persiste en subsuelo, evaluar subsolado localizado en piso semi-seco y análisis físico de textura."
                ),
                ecologicalAdaptation = ecoZone.displayName,
                priority = UrgencyLevel.ALTO
            )
        }

        return list
    }

    fun resolveBolivianEcoZone(location: AgriculturalLocation): BolivianEcoZone {
        val regionRaw = location.ecologicalRegion.orEmpty().lowercase(Locale.ROOT)
        val deptRaw = location.departmentName.lowercase(Locale.ROOT)
        val provRaw = location.provinceName.lowercase(Locale.ROOT)
        val combined = "$regionRaw $deptRaw $provRaw"

        return when {
            regionRaw.contains("yunga") || provRaw.contains("yungas") || provRaw.contains("caranavi") ||
                provRaw.contains("larecaja") || provRaw.contains("chapare") -> BolivianEcoZone.YUNGAS
            regionRaw.contains("chaco") || provRaw.contains("gran chaco") || provRaw.contains("cordillera") ||
                provRaw.contains("luis calvo") || provRaw.contains("hernando siles") || provRaw.contains("o'connor") ->
                BolivianEcoZone.CHACO
            regionRaw.contains("amazon") || deptRaw.contains("pando") ||
                (deptRaw.contains("beni") && (provRaw.contains("vaca díez") || provRaw.contains("mamoré") || provRaw.contains("iténez"))) ->
                BolivianEcoZone.AMAZONIA
            regionRaw.contains("llano") || deptRaw.contains("santa cruz") || deptRaw.contains("beni") ->
                BolivianEcoZone.LLANOS
            regionRaw.contains("valle") || deptRaw.contains("cochabamba") || deptRaw.contains("chuquisaca") ||
                deptRaw.contains("tarija") || combined.contains("valle") -> BolivianEcoZone.VALLES
            else -> BolivianEcoZone.ALTIPLANO
        }
    }
}
