package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.NasaPowerDailyPoint
import com.example.ui.theme.AzulCieloNasa
import com.example.ui.theme.AzulCieloSuave
import com.example.ui.theme.BlancoPuro
import com.example.ui.theme.BordeSutil
import com.example.ui.theme.DoradoAltiplano
import com.example.ui.theme.TerracotaQuinua
import com.example.ui.theme.VerdeBosqueAndino
import com.example.ui.theme.VerdeHojaCultivo
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

@Composable
fun NasaPowerEvolutionChartsSection(
    dailyPoints: List<NasaPowerDailyPoint>,
    periodDays: Int,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SoilWetnessEvolutionCard(dailyPoints = dailyPoints, periodDays = periodDays)
        ThermalSolarPrecipEvolutionCard(dailyPoints = dailyPoints, periodDays = periodDays)
    }
}

@Composable
private fun SoilWetnessEvolutionCard(
    dailyPoints: List<NasaPowerDailyPoint>,
    periodDays: Int
) {
    val validTopCount = dailyPoints.count { it.gwetTopPercent != null }
    val validRootCount = dailyPoints.count { it.gwetRootPercent != null }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("nasa_moisture_chart_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = BlancoPuro),
        border = BorderStroke(1.2.dp, AzulCieloNasa.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Evolución humedad relativa ($periodDays días)",
                    style = MaterialTheme.typography.titleSmall,
                    color = AzulCieloNasa,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "GWETTOP / GWETROOT",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (validTopCount >= 2 || validRootCount >= 2) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(144.dp)
                        .testTag("nasa_moisture_canvas")
                ) {
                    val leftPad = 12.dp.toPx()
                    val rightPad = 12.dp.toPx()
                    val topPad = 12.dp.toPx()
                    val bottomPad = 12.dp.toPx()
                    val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                    val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                    val stepX = chartW / max(1, dailyPoints.size - 1)

                    // Guías 25%, 50%, 75%
                    listOf(25f, 50f, 75f).forEach { level ->
                        val y = topPad + chartH * (1f - level / 100f)
                        drawLine(
                            color = BordeSutil.copy(alpha = 0.65f),
                            start = Offset(leftPad, y),
                            end = Offset(leftPad + chartW, y),
                            strokeWidth = 1.5f
                        )
                    }

                    // Dibuja segmentos solo entre puntos válidos (NUNCA rellena faltantes con cero)
                    drawNullableSeries(
                        points = dailyPoints.map { it.gwetRootPercent },
                        stepX = stepX,
                        leftPad = leftPad,
                        topPad = topPad,
                        chartH = chartH,
                        minVal = 0.0,
                        maxVal = 100.0,
                        color = VerdeHojaCultivo,
                        strokeWidth = 4.5f
                    )
                    drawNullableSeries(
                        points = dailyPoints.map { it.gwetTopPercent },
                        stepX = stepX,
                        leftPad = leftPad,
                        topPad = topPad,
                        chartH = chartH,
                        minVal = 0.0,
                        maxVal = 100.0,
                        color = AzulCieloNasa,
                        strokeWidth = 5f
                    )
                }

                AxisDateRow(dailyPoints = dailyPoints)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NasaLegendDot(color = AzulCieloNasa, label = "Superficial 0–5 cm (%)")
                    NasaLegendDot(color = VerdeHojaCultivo, label = "Radicular 0–100 cm (%)")
                }
            } else {
                Text(
                    text = "Datos válidos insuficientes para trazar la serie de humedad relativa (los días faltantes se omiten sin sustituirse por cero).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ThermalSolarPrecipEvolutionCard(
    dailyPoints: List<NasaPowerDailyPoint>,
    periodDays: Int
) {
    val validTemps = dailyPoints.mapNotNull { it.surfaceTempC }
    val validPrecip = dailyPoints.mapNotNull { it.precipitationMm }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("nasa_thermal_precip_chart_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = BlancoPuro),
        border = BorderStroke(1.2.dp, BordeSutil)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Temp. superficial y lluvia ($periodDays días)",
                    style = MaterialTheme.typography.titleSmall,
                    color = VerdeBosqueAndino,
                    fontWeight = FontWeight.Bold
                )
                if (validPrecip.isNotEmpty()) {
                    Text(
                        text = String.format(Locale.US, "Acum: %.1f mm", validPrecip.sum()),
                        style = MaterialTheme.typography.labelMedium,
                        color = AzulCieloNasa,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (validTemps.size >= 2 || validPrecip.isNotEmpty()) {
                val minTemp = min(validTemps.minOrNull() ?: 0.0, 0.0) - 2.0
                val maxTemp = max((validTemps.maxOrNull() ?: 25.0) + 2.0, minTemp + 8.0)
                val maxRain = max(validPrecip.maxOrNull() ?: 10.0, 10.0)

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .testTag("nasa_thermal_precip_canvas")
                ) {
                    val leftPad = 12.dp.toPx()
                    val rightPad = 12.dp.toPx()
                    val topPad = 12.dp.toPx()
                    val bottomPad = 12.dp.toPx()
                    val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                    val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                    val slotW = chartW / max(1, dailyPoints.size)
                    val barW = (slotW * 0.56f).coerceIn(2f, 24f)

                    // Barras de precipitación (solo para días con PRECTOTCORR válido != null)
                    dailyPoints.forEachIndexed { idx, p ->
                        val rain = p.precipitationMm ?: return@forEachIndexed
                        val ratio = (rain / maxRain).toFloat().coerceIn(0f, 1f)
                        val barH = max(3f, chartH * ratio)
                        val x = leftPad + idx * slotW + (slotW - barW) / 2f
                        val y = topPad + chartH - barH
                        drawRoundRect(
                            color = if (rain > 0.1) AzulCieloNasa.copy(alpha = 0.65f) else AzulCieloSuave,
                            topLeft = Offset(x, y),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(3f, 3f)
                        )
                    }

                    // Curva de temperatura superficial TS (°C)
                    if (validTemps.size >= 2) {
                        val stepX = chartW / max(1, dailyPoints.size - 1)
                        drawNullableSeries(
                            points = dailyPoints.map { it.surfaceTempC },
                            stepX = stepX,
                            leftPad = leftPad,
                            topPad = topPad,
                            chartH = chartH,
                            minVal = minTemp,
                            maxVal = maxTemp,
                            color = TerracotaQuinua,
                            strokeWidth = 4.5f
                        )
                    }
                }

                AxisDateRow(dailyPoints = dailyPoints)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NasaLegendDot(color = TerracotaQuinua, label = "Temp. superficial TS (°C)")
                    NasaLegendDot(color = AzulCieloNasa, label = "Lluvia diaria PRECTOTCORR (mm)")
                    NasaLegendDot(color = DoradoAltiplano, label = "Huecos = sin dato")
                }
            } else {
                Text(
                    text = "Sin suficientes valores válidos de TS o PRECTOTCORR en el período.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawNullableSeries(
    points: List<Double?>,
    stepX: Float,
    leftPad: Float,
    topPad: Float,
    chartH: Float,
    minVal: Double,
    maxVal: Double,
    color: Color,
    strokeWidth: Float
) {
    val span = (maxVal - minVal).coerceAtLeast(1.0)
    var currentPath: Path? = null
    points.forEachIndexed { idx, value ->
        if (value == null) {
            currentPath?.let { path ->
                drawPath(path = path, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
            }
            currentPath = null
        } else {
            val ratio = ((value - minVal) / span).toFloat().coerceIn(0f, 1f)
            val x = leftPad + idx * stepX
            val y = topPad + chartH * (1f - ratio)
            if (currentPath == null) {
                currentPath = Path().apply { moveTo(x, y) }
            } else {
                currentPath?.lineTo(x, y)
            }
            drawCircle(color = color, radius = if (points.size <= 32) 4.5f else 2.5f, center = Offset(x, y))
        }
    }
    currentPath?.let { path ->
        drawPath(path = path, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
    }
}

@Composable
private fun AxisDateRow(dailyPoints: List<NasaPowerDailyPoint>) {
    if (dailyPoints.isEmpty()) return
    val mid = dailyPoints[dailyPoints.size / 2]
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = dailyPoints.first().dateLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (dailyPoints.size > 4) {
            Text(
                text = mid.dateLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = dailyPoints.last().dateLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun NasaLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(
            color = color,
            shape = RoundedCornerShape(50),
            modifier = Modifier.height(8.dp)
        ) {
            Spacer(modifier = Modifier.padding(horizontal = 4.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
