package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.NasaPowerAgroSeries
import com.example.model.ParcelSlopeLevel
import com.example.model.PhenologicalStage
import com.example.model.SoilConservationRecommendation
import com.example.model.SoilConsultationContext
import com.example.model.SoilCropOption
import com.example.model.SoilDiagnosisReport
import com.example.model.SoilParameterSummary
import com.example.ui.theme.AzulCieloNasa
import com.example.ui.theme.AzulCieloSuave
import com.example.ui.theme.BlancoPuro
import com.example.ui.theme.BordeSutil
import com.example.ui.theme.DoradoSuave
import com.example.ui.theme.TerracotaQuinua
import com.example.ui.theme.UrgenciaAmbar
import com.example.ui.theme.UrgenciaAmbarFondo
import com.example.ui.theme.VerdeBosqueAndino
import com.example.ui.theme.VerdeHojaCultivo
import com.example.ui.theme.VerdeMentaSuave
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NasaPowerTelemetryPanelCard(
    series: NasaPowerAgroSeries,
    isOnline: Boolean
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("nasa_telemetry_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = AzulCieloSuave),
        border = BorderStroke(1.4.dp, AzulCieloNasa.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.SatelliteAlt,
                        contentDescription = "Telemetría NASA POWER",
                        tint = AzulCieloNasa
                    )
                    Column {
                        Text(
                            text = "NASA POWER · ${series.municipalityName}",
                            style = MaterialTheme.typography.titleMedium,
                            color = AzulCieloNasa,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${series.sourceName} · community=${series.community} · ${series.timeStandard}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    color = BlancoPuro,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, AzulCieloNasa.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = if (isOnline) "Histórico satelital" else "Caché offline",
                        style = MaterialTheme.typography.labelSmall,
                        color = AzulCieloNasa,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Metadatos geográficos, resolución espacial y retardo de publicación
            Surface(
                color = BlancoPuro.copy(alpha = 0.85f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = String.format(
                            Locale.US,
                            "Coordenadas consultadas: %.4f, %.4f · Último dato publicado: %s",
                            series.queriedLatitude,
                            series.queriedLongitude,
                            series.latestObservationDateIso
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = VerdeBosqueAndino,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Resolución espacial: ${series.spatialResolutionNote}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Ventana ${series.periodDays} días · Días válidos: ${series.validDaysCount} · Faltantes (fill_value): ${series.missingDaysCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AzulCieloNasa
                    )
                }
            }

            // Humedad superficial relativa (GWETTOP) y radicular (GWETROOT)
            MoistureMetricBar(
                title = "Humedad superficial relativa (GWETTOP · 0–5 cm)",
                summary = series.gwetTopSummary,
                accentColor = AzulCieloNasa
            )
            MoistureMetricBar(
                title = "Humedad relativa zona radicular (GWETROOT · 0–100 cm)",
                summary = series.gwetRootSummary,
                accentColor = VerdeHojaCultivo
            )
            Text(
                text = "${series.moistureTrend.label}: ${series.moistureTrend.detail} (Grado de saturación 0–100%, no contenido volumétrico ni sensor físico en parcela).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Indicadores térmicos, radiación solar y lluvia histórica
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiniMetricTile(
                    icon = Icons.Filled.Thermostat,
                    label = "Temp. superficial (TS)",
                    value = formatScalar(series.surfaceTempSummary.latestValue, "°C"),
                    sub = formatMinMaxAvg(series.surfaceTempSummary, "°C"),
                    tint = TerracotaQuinua,
                    modifier = Modifier.weight(1f)
                )
                MiniMetricTile(
                    icon = Icons.Filled.WbSunny,
                    label = "Radiación solar",
                    value = formatScalar(series.solarRadiationSummary.averageValue, "kWh/m²/d"),
                    sub = "Unidad API: ${series.solarRadiationSummary.units}",
                    tint = UrgenciaAmbar,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiniMetricTile(
                    icon = Icons.Filled.WaterDrop,
                    label = "Lluvia histórica (PRECTOTCORR)",
                    value = formatScalar(series.precipitationSummary.accumulatedValue, "mm"),
                    sub = "Máx diario: ${formatScalar(series.precipitationSummary.maxValue, "mm")}",
                    tint = AzulCieloNasa,
                    modifier = Modifier.weight(1f)
                )
                MiniMetricTile(
                    icon = Icons.Filled.Info,
                    label = "Aire 2 m (T2M / RH2M)",
                    value = "${formatScalar(series.airTemp2mSummary.averageValue, "°C")} · ${formatScalar(series.relativeHumidity2mSummary.averageValue, "%")}",
                    sub = "Promedios del período (${series.periodDays}d)",
                    tint = VerdeBosqueAndino,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MoistureMetricBar(
    title: String,
    summary: SoilParameterSummary,
    accentColor: Color
) {
    val latestPct = summary.latestValue
    val ratioStr = latestPct?.let { String.format(Locale.US, "%.2f", it / 100.0) } ?: "s/d"
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = VerdeBosqueAndino,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (latestPct != null) {
                    String.format(Locale.US, "%.0f%% (índice %s)", latestPct, ratioStr)
                } else {
                    "Sin dato válido"
                },
                style = MaterialTheme.typography.labelMedium,
                color = accentColor,
                fontWeight = FontWeight.Bold
            )
        }
        LinearProgressIndicator(
            progress = { ((latestPct ?: 0.0) / 100.0).toFloat().coerceIn(0f, 1f) },
            color = accentColor,
            trackColor = BlancoPuro,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
        )
        Text(
            text = if (summary.averageValue != null) {
                String.format(
                    Locale.US,
                    "Prom: %.0f%% · Mín: %.0f%% · Máx: %.0f%% (%d días válidos)",
                    summary.averageValue,
                    summary.minValue ?: summary.averageValue,
                    summary.maxValue ?: summary.averageValue,
                    summary.validCount
                )
            } else {
                "Sin lecturas válidas para calcular estadísticas en el período."
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MiniMetricTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    sub: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = BlancoPuro,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, BordeSutil)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = VerdeBosqueAndino,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SoilConsultationContextCard(
    context: SoilConsultationContext,
    onSelectCrop: (SoilCropOption) -> Unit,
    onSelectStage: (PhenologicalStage) -> Unit,
    onSelectSlope: (ParcelSlopeLevel) -> Unit,
    onObservationChange: (String) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("soil_consultation_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = BlancoPuro),
        border = BorderStroke(1.2.dp, BordeSutil)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Eco, contentDescription = null, tint = VerdeHojaCultivo)
                Text(
                    text = "Contexto Agronómico de tu Parcela",
                    style = MaterialTheme.typography.titleMedium,
                    color = VerdeBosqueAndino,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "Personaliza el plan de conservación según cultivo, etapa, pendiente y observación en campo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text("Cultivo", style = MaterialTheme.typography.labelMedium, color = VerdeBosqueAndino)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SoilCropOption.entries.forEach { crop ->
                    FilterChip(
                        selected = context.crop == crop,
                        onClick = { onSelectCrop(crop) },
                        label = { Text(crop.displayName) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VerdeBosqueAndino,
                            selectedLabelColor = BlancoPuro
                        ),
                        modifier = Modifier.testTag("soil_crop_${crop.name}")
                    )
                }
            }

            Text("Etapa fenológica", style = MaterialTheme.typography.labelMedium, color = VerdeBosqueAndino)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PhenologicalStage.entries.forEach { stage ->
                    FilterChip(
                        selected = context.phenologicalStage == stage,
                        onClick = { onSelectStage(stage) },
                        label = { Text(stage.displayName) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AzulCieloNasa,
                            selectedLabelColor = BlancoPuro
                        ),
                        modifier = Modifier.testTag("soil_stage_${stage.name}")
                    )
                }
            }

            Text("Pendiente del terreno", style = MaterialTheme.typography.labelMedium, color = VerdeBosqueAndino)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ParcelSlopeLevel.entries.forEach { slope ->
                    FilterChip(
                        selected = context.slopeLevel == slope,
                        onClick = { onSelectSlope(slope) },
                        label = { Text(slope.displayName) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VerdeHojaCultivo,
                            selectedLabelColor = BlancoPuro
                        ),
                        modifier = Modifier.testTag("soil_slope_${slope.name}")
                    )
                }
            }

            OutlinedTextField(
                value = context.farmerObservation,
                onValueChange = onObservationChange,
                label = { Text("Observación del suelo en campo (opcional)") },
                placeholder = { Text("Ej. viento fuerte, costra superficial, erosión en ladera o encharcamiento") },
                singleLine = false,
                maxLines = 3,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = VerdeBosqueAndino,
                    focusedLabelColor = VerdeBosqueAndino
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("soil_farmer_observation_input")
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SoilDiagnosisSummaryCard(diagnosis: SoilDiagnosisReport) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("soil_diagnosis_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = BlancoPuro),
        border = BorderStroke(1.2.dp, BordeSutil)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Terrain, contentDescription = null, tint = TerracotaQuinua)
                    Column {
                        Text(
                            text = "Diagnóstico Agroclimático Orientativo",
                            style = MaterialTheme.typography.titleMedium,
                            color = VerdeBosqueAndino,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = diagnosis.ecologicalZoneLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = AzulCieloNasa
                        )
                    }
                }
                UrgencyPill(urgency = diagnosis.riskLevel)
            }

            Surface(
                color = VerdeMentaSuave,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = diagnosis.headline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = VerdeBosqueAndino,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(10.dp)
                )
            }

            Text(
                text = diagnosis.moistureInterpretation,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = diagnosis.thermalSolarInterpretation,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = diagnosis.rainBalanceInterpretation,
                style = MaterialTheme.typography.bodySmall,
                color = AzulCieloNasa,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SoilRecommendationCard(rec: SoilConservationRecommendation) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("soil_rec_${rec.category.name}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = BlancoPuro),
        border = BorderStroke(1.2.dp, BordeSutil)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(color = VerdeMentaSuave, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = rec.category.badgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = VerdeBosqueAndino,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Surface(color = AzulCieloSuave, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = rec.ecologicalAdaptation,
                        style = MaterialTheme.typography.labelSmall,
                        color = AzulCieloNasa,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = rec.title,
                style = MaterialTheme.typography.titleMedium,
                color = VerdeBosqueAndino,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = rec.rationale,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            rec.actionSteps.forEachIndexed { idx, step ->
                Text(
                    text = "${idx + 1}. $step",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun SoilScientificLimitationsCard(warnings: List<String>) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("soil_scientific_limitations_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = UrgenciaAmbarFondo),
        border = BorderStroke(1.4.dp, UrgenciaAmbar.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Science, contentDescription = "Limitaciones científicas", tint = UrgenciaAmbar)
                Text(
                    text = "Limitaciones Científicas Obligatorias",
                    style = MaterialTheme.typography.titleMedium,
                    color = VerdeBosqueAndino,
                    fontWeight = FontWeight.Bold
                )
            }
            warnings.forEach { warning ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = UrgenciaAmbar,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(14.dp)
                    )
                    Text(
                        text = warning,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Surface(
                color = DoradoSuave,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Layers, contentDescription = null, tint = VerdeBosqueAndino, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Este módulo NO sustituye el análisis físico-químico de suelo en laboratorio agrícola.",
                        style = MaterialTheme.typography.labelMedium,
                        color = VerdeBosqueAndino,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

private fun formatScalar(value: Double?, unit: String): String {
    if (value == null) return "Sin dato"
    return String.format(Locale.US, "%.1f %s", value, unit)
}

private fun formatMinMaxAvg(summary: SoilParameterSummary, unit: String): String {
    val min = summary.minValue
    val max = summary.maxValue
    val avg = summary.averageValue
    if (min == null || max == null || avg == null) return "Sin serie suficiente"
    return String.format(Locale.US, "Prom %.1f · Mín %.1f / Máx %.1f %s", avg, min, max, unit)
}
