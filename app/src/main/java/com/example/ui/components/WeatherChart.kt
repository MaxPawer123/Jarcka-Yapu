package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.DailyForecastPoint
import com.example.model.HourlyForecastPoint
import com.example.ui.theme.AzulCieloNasa
import com.example.ui.theme.AzulCieloSuave
import com.example.ui.theme.BlancoPuro
import com.example.ui.theme.BordeSutil
import com.example.ui.theme.TerracotaQuinua
import com.example.ui.theme.VerdeBosqueAndino
import com.example.ui.theme.VerdeHojaCultivo
import com.example.ui.theme.VerdeMentaSuave
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

@Composable
fun WeatherForecastChartsSection(
    hourlyForecast: List<HourlyForecastPoint>,
    dailyForecast: List<DailyForecastPoint>,
    modifier: Modifier = Modifier
) {
    var selectedMode by remember { mutableIntStateOf(0) } // 0 = 7 días, 1 = Próximas 24h
    val next24h = remember(hourlyForecast) { hourlyForecast.take(24) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = selectedMode == 0,
                onClick = { selectedMode = 0 },
                label = { Text("Tendencia 7 días") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = VerdeBosqueAndino,
                    selectedLabelColor = BlancoPuro
                ),
                modifier = Modifier.testTag("chart_mode_7d")
            )
            FilterChip(
                selected = selectedMode == 1,
                onClick = { selectedMode = 1 },
                label = { Text("Próximas 24 horas") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = AzulCieloNasa,
                    selectedLabelColor = BlancoPuro
                ),
                modifier = Modifier.testTag("chart_mode_24h")
            )
        }

        TemperatureChartCard(
            useHourly = selectedMode == 1 && next24h.size >= 2,
            hourly = next24h,
            daily = dailyForecast
        )

        PrecipitationChartCard(
            useHourly = selectedMode == 1 && next24h.size >= 2,
            hourly = next24h,
            daily = dailyForecast
        )
    }
}

@Composable
private fun TemperatureChartCard(
    useHourly: Boolean,
    hourly: List<HourlyForecastPoint>,
    daily: List<DailyForecastPoint>
) {
    val maxValues = remember(useHourly, hourly, daily) {
        if (useHourly) hourly.map { it.temperatureC } else daily.map { it.tempMaxC }
    }
    val minValues = remember(useHourly, hourly, daily) {
        if (useHourly) emptyList() else daily.map { it.tempMinC }
    }
    val labels = remember(useHourly, hourly, daily) {
        if (useHourly) {
            hourly.mapIndexed { idx, p -> if (idx % 4 == 0) p.hourLabel else "" }
        } else {
            daily.map { it.dayLabel }
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("weather_temp_chart_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = BlancoPuro),
        border = BorderStroke(1.2.dp, BordeSutil)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (useHourly) "Temperatura por hora (°C)" else "Temperatura 7 días (Máx / Mín °C)",
                    style = MaterialTheme.typography.titleSmall,
                    color = VerdeBosqueAndino,
                    fontWeight = FontWeight.Bold
                )
                if (maxValues.isNotEmpty()) {
                    val topVal = maxValues.maxOrNull() ?: 0.0
                    val lowVal = (minValues.ifEmpty { maxValues }).minOrNull() ?: 0.0
                    Text(
                        text = String.format(Locale.US, "%.1f° / %.1f°", lowVal, topVal),
                        style = MaterialTheme.typography.labelMedium,
                        color = TerracotaQuinua,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (maxValues.size >= 2) {
                val allValues = maxValues + minValues
                val rawMin = allValues.minOrNull() ?: 0.0
                val rawMax = allValues.maxOrNull() ?: 10.0
                val yMin = min(rawMin, 0.0) - 2.0
                val yMax = max(rawMax + 2.0, yMin + 6.0)

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .testTag("weather_temp_canvas")
                ) {
                    val leftPad = 14.dp.toPx()
                    val rightPad = 14.dp.toPx()
                    val topPad = 12.dp.toPx()
                    val bottomPad = 12.dp.toPx()
                    val chartWidth = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                    val chartHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                    fun mapY(v: Double): Float {
                        val ratio = ((v - yMin) / (yMax - yMin)).toFloat().coerceIn(0f, 1f)
                        return topPad + chartHeight * (1f - ratio)
                    }

                    // Línea de referencia 0 °C (umbral helada)
                    if (0.0 in yMin..yMax) {
                        val zeroY = mapY(0.0)
                        drawLine(
                            color = AzulCieloNasa.copy(alpha = 0.45f),
                            start = Offset(leftPad, zeroY),
                            end = Offset(leftPad + chartWidth, zeroY),
                            strokeWidth = 2f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                        )
                    }

                    val stepX = chartWidth / max(1, maxValues.size - 1)

                    // Línea Máxima o Horaria
                    val maxPath = Path()
                    maxValues.forEachIndexed { idx, value ->
                        val x = leftPad + idx * stepX
                        val y = mapY(value)
                        if (idx == 0) maxPath.moveTo(x, y) else maxPath.lineTo(x, y)
                    }
                    drawPath(
                        path = maxPath,
                        color = TerracotaQuinua,
                        style = Stroke(width = 5f, cap = StrokeCap.Round)
                    )
                    maxValues.forEachIndexed { idx, value ->
                        val x = leftPad + idx * stepX
                        val y = mapY(value)
                        drawCircle(color = TerracotaQuinua, radius = 5.5f, center = Offset(x, y))
                    }

                    // Línea Mínima (modo 7 días)
                    if (minValues.size == maxValues.size) {
                        val minPath = Path()
                        minValues.forEachIndexed { idx, value ->
                            val x = leftPad + idx * stepX
                            val y = mapY(value)
                            if (idx == 0) minPath.moveTo(x, y) else minPath.lineTo(x, y)
                        }
                        drawPath(
                            path = minPath,
                            color = AzulCieloNasa,
                            style = Stroke(width = 5f, cap = StrokeCap.Round)
                        )
                        minValues.forEachIndexed { idx, value ->
                            val x = leftPad + idx * stepX
                            val y = mapY(value)
                            drawCircle(color = AzulCieloNasa, radius = 5.5f, center = Offset(x, y))
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    labels.filter { it.isNotBlank() }.forEach { lbl ->
                        Text(
                            text = lbl,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 10.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ChartLegendDot(
                        color = TerracotaQuinua,
                        text = if (useHourly) "Temp. horaria (°C)" else "Máxima diaria"
                    )
                    if (!useHourly) {
                        ChartLegendDot(color = AzulCieloNasa, text = "Mínima diaria")
                    }
                    ChartLegendDot(color = AzulCieloNasa.copy(alpha = 0.55f), text = "Línea 0 °C")
                }
            }
        }
    }
}

@Composable
private fun PrecipitationChartCard(
    useHourly: Boolean,
    hourly: List<HourlyForecastPoint>,
    daily: List<DailyForecastPoint>
) {
    val rainMmValues = remember(useHourly, hourly, daily) {
        if (useHourly) hourly.map { it.precipitationMm } else daily.map { it.precipitationSumMm }
    }
    val probValues = remember(useHourly, hourly, daily) {
        if (useHourly) hourly.map { it.precipitationProbabilityPct } else daily.map { it.precipitationProbabilityMaxPct }
    }
    val labels = remember(useHourly, hourly, daily) {
        if (useHourly) {
            hourly.mapIndexed { idx, p -> if (idx % 4 == 0) p.hourLabel else "" }
        } else {
            daily.map { it.dayLabel }
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("weather_precip_chart_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = BlancoPuro),
        border = BorderStroke(1.2.dp, BordeSutil)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (useHourly) "Precipitación por hora (mm)" else "Precipitación 7 días (mm y prob.)",
                    style = MaterialTheme.typography.titleSmall,
                    color = AzulCieloNasa,
                    fontWeight = FontWeight.Bold
                )
                val totalRain = rainMmValues.sum()
                Text(
                    text = String.format(Locale.US, "Total: %.1f mm", totalRain),
                    style = MaterialTheme.typography.labelMedium,
                    color = VerdeBosqueAndino,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (rainMmValues.isNotEmpty()) {
                val maxRain = max(rainMmValues.maxOrNull() ?: 5.0, 5.0)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                        .testTag("weather_precip_canvas")
                ) {
                    val leftPad = 10.dp.toPx()
                    val rightPad = 10.dp.toPx()
                    val topPad = 10.dp.toPx()
                    val bottomPad = 10.dp.toPx()
                    val chartWidth = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                    val chartHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                    val slotWidth = chartWidth / max(1, rainMmValues.size)
                    val barWidth = (slotWidth * 0.56f).coerceIn(4f, 36f)

                    // Línea base
                    drawLine(
                        color = BordeSutil,
                        start = Offset(leftPad, topPad + chartHeight),
                        end = Offset(leftPad + chartWidth, topPad + chartHeight),
                        strokeWidth = 2f
                    )

                    rainMmValues.forEachIndexed { idx, mm ->
                        val ratio = (mm / maxRain).toFloat().coerceIn(0f, 1f)
                        val barH = max(4f, chartHeight * ratio)
                        val x = leftPad + idx * slotWidth + (slotWidth - barWidth) / 2f
                        val y = topPad + chartHeight - barH
                        drawRoundRect(
                            color = if (mm > 0.1) AzulCieloNasa else AzulCieloSuave,
                            topLeft = Offset(x, y),
                            size = Size(barWidth, barH),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                    }

                    // Curva de probabilidad (%)
                    if (probValues.size >= 2) {
                        val probPath = Path()
                        probValues.forEachIndexed { idx, pct ->
                            val x = leftPad + idx * slotWidth + slotWidth / 2f
                            val y = topPad + chartHeight * (1f - (pct / 100f).coerceIn(0f, 1f))
                            if (idx == 0) probPath.moveTo(x, y) else probPath.lineTo(x, y)
                        }
                        drawPath(
                            path = probPath,
                            color = VerdeHojaCultivo,
                            style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    labels.filter { it.isNotBlank() }.forEach { lbl ->
                        Text(
                            text = lbl,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 10.dp)
                        )
                    }
                }

                if (!useHourly && daily.isNotEmpty()) {
                    val totalEt0 = daily.sumOf { it.et0FaoEvapotranspirationMm }
                    Surface(
                        color = VerdeMentaSuave.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = String.format(
                                Locale.US,
                                "Evapotranspiración ET0 acumulada (7 días): %.1f mm vs. Lluvia prevista: %.1f mm.",
                                totalEt0,
                                rainMmValues.sum()
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = VerdeBosqueAndino,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ChartLegendDot(color = AzulCieloNasa, text = "Precipitación (mm)")
                    ChartLegendDot(color = VerdeHojaCultivo, text = "Probabilidad (%)")
                }
            }
        }
    }
}

@Composable
private fun ChartLegendDot(color: Color, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Surface(
            color = color,
            shape = RoundedCornerShape(50),
            modifier = Modifier.height(8.dp).padding(0.dp)
        ) {
            Spacer(modifier = Modifier.padding(horizontal = 4.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
