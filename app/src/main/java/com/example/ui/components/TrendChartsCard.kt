package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.DailyClimatePoint
import com.example.model.DailySoilPoint
import com.example.ui.theme.AzulCieloNasa
import com.example.ui.theme.AzulCieloSuave
import com.example.ui.theme.BordeSutil
import com.example.ui.theme.FondoTierraClara
import com.example.ui.theme.TerracotaQuinua
import com.example.ui.theme.VerdeBosqueAndino
import com.example.ui.theme.VerdeHojaCultivo
import com.example.ui.theme.VerdeMentaSuave
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

@Composable
fun TemperatureHumidityTrendCard(
    points: List<DailyClimatePoint>,
    modifier: Modifier = Modifier
) {
    if (points.size < 2) return
    var selectedIdx by remember(points) { mutableIntStateOf(points.lastIndex) }
    val safeIdx = selectedIdx.coerceIn(0, points.lastIndex)
    val selected = points[safeIdx]

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("weather_trend_chart_card"),
        color = FondoTierraClara,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, BordeSutil)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ShowChart,
                    contentDescription = null,
                    tint = AzulCieloNasa,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Tendencia últimos 7 días · Temperatura y Humedad",
                    style = MaterialTheme.typography.titleSmall,
                    color = VerdeBosqueAndino,
                    fontWeight = FontWeight.Bold
                )
            }

            // Detalle interactivo del día seleccionado
            Surface(
                color = AzulCieloSuave.copy(alpha = 0.7f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Día ${selected.dateLabel}",
                        style = MaterialTheme.typography.labelLarge,
                        color = VerdeBosqueAndino,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            "Mín %.1f° · Máx %.1f° · Hum %d%%",
                            selected.minTempC,
                            selected.maxTempC,
                            selected.humidityPct
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = AzulCieloNasa,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Leyenda de temperatura
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChartLegendItem(color = TerracotaQuinua, label = "Máxima (°C)")
                ChartLegendItem(color = AzulCieloNasa, label = "Mínima (°C)")
                if (points.any { it.minTempC <= 3.0 }) {
                    ChartLegendItem(color = Color(0xFFC62828), label = "0 °C Helada")
                }
            }

            // Gráfico 1: Temperaturas mínimas y máximas (7 días)
            DualLineTrendCanvas(
                primaryValues = points.map { it.maxTempC.toFloat() },
                secondaryValues = points.map { it.minTempC.toFloat() },
                primaryColor = TerracotaQuinua,
                secondaryColor = AzulCieloNasa,
                selectedIndex = safeIdx,
                frostReferenceValue = 0f,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
                    .testTag("temperature_trend_canvas")
            )

            // Leyenda de humedad relativa
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChartLegendItem(color = VerdeHojaCultivo, label = "Humedad relativa (%)")
            }

            // Gráfico 2: Tendencia de Humedad Relativa (7 días)
            HumidityAreaBarCanvas(
                humidityValues = points.map { it.humidityPct },
                selectedIndex = safeIdx,
                barColor = VerdeHojaCultivo,
                accentLineColor = AzulCieloNasa,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .testTag("humidity_trend_canvas")
            )

            // Selector interactivo de días
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                points.forEachIndexed { idx, pt ->
                    val isSelected = idx == safeIdx
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(width = 54.dp, height = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { selectedIdx = idx }
                            .testTag("weather_day_chip_$idx")
                    ) {
                        Surface(
                            color = if (isSelected) VerdeBosqueAndino else Color.White,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (isSelected) VerdeBosqueAndino else BordeSutil),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = pt.dateLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) Color.White else VerdeBosqueAndino,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SoilMoistureTrendCard(
    points: List<DailySoilPoint>,
    modifier: Modifier = Modifier
) {
    if (points.size < 2) return
    var selectedIdx by remember(points) { mutableIntStateOf(points.lastIndex) }
    val safeIdx = selectedIdx.coerceIn(0, points.lastIndex)
    val selected = points[safeIdx]

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("soil_trend_chart_card"),
        color = FondoTierraClara,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, BordeSutil)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ShowChart,
                    contentDescription = null,
                    tint = VerdeHojaCultivo,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Tendencia de humedad y temperatura del suelo (7 días)",
                    style = MaterialTheme.typography.titleSmall,
                    color = VerdeBosqueAndino,
                    fontWeight = FontWeight.Bold
                )
            }

            Surface(
                color = VerdeMentaSuave.copy(alpha = 0.7f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Obs. ${selected.dateLabel}",
                        style = MaterialTheme.typography.labelLarge,
                        color = VerdeBosqueAndino,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            "Sup %d%% · Raíz %d%% · T.Suelo %.1f°C",
                            selected.surfaceMoisturePct,
                            selected.rootMoisturePct,
                            selected.soilTempC
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = VerdeBosqueAndino,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChartLegendItem(color = VerdeBosqueAndino, label = "Radicular %")
                ChartLegendItem(color = AzulCieloNasa, label = "Superficial %")
            }

            DualLineTrendCanvas(
                primaryValues = points.map { it.rootMoisturePct.toFloat() },
                secondaryValues = points.map { it.surfaceMoisturePct.toFloat() },
                primaryColor = VerdeBosqueAndino,
                secondaryColor = AzulCieloNasa,
                selectedIndex = safeIdx,
                fixedMin = 0f,
                fixedMax = 100f,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(118.dp)
                    .testTag("soil_trend_canvas")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                points.forEachIndexed { idx, pt ->
                    val isSelected = idx == safeIdx
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(width = 54.dp, height = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { selectedIdx = idx }
                            .testTag("soil_day_chip_$idx")
                    ) {
                        Surface(
                            color = if (isSelected) VerdeHojaCultivo else Color.White,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (isSelected) VerdeHojaCultivo else BordeSutil),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = pt.dateLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) Color.White else VerdeBosqueAndino,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DualLineTrendCanvas(
    primaryValues: List<Float>,
    secondaryValues: List<Float>,
    primaryColor: Color,
    secondaryColor: Color,
    selectedIndex: Int,
    frostReferenceValue: Float? = null,
    fixedMin: Float? = null,
    fixedMax: Float? = null,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val count = min(primaryValues.size, secondaryValues.size)
        if (count < 2) return@Canvas

        val padH = 14.dp.toPx()
        val padV = 12.dp.toPx()
        val chartW = (size.width - padH * 2).coerceAtLeast(1f)
        val chartH = (size.height - padV * 2).coerceAtLeast(1f)

        val rawMin = fixedMin ?: min(primaryValues.min(), secondaryValues.min())
        val rawMax = fixedMax ?: max(primaryValues.max(), secondaryValues.max())
        val span = (rawMax - rawMin).let { if (it < 2f) 4f else it }
        val minVal = if (fixedMin != null) rawMin else rawMin - span * 0.12f
        val maxVal = if (fixedMax != null) rawMax else rawMax + span * 0.12f
        val effectiveSpan = (maxVal - minVal).coerceAtLeast(1f)

        fun mapY(v: Float): Float {
            val norm = ((v - minVal) / effectiveSpan).coerceIn(0f, 1f)
            return padV + chartH * (1f - norm)
        }

        fun mapX(i: Int): Float = padH + (chartW * i) / (count - 1).coerceAtLeast(1)

        // Cuadrícula horizontal sutil
        for (step in 0..3) {
            val gy = padV + chartH * (step / 3f)
            drawLine(
                color = Color(0xFFDDE5DF),
                start = Offset(padH, gy),
                end = Offset(size.width - padH, gy),
                strokeWidth = 1.dp.toPx()
            )
        }

        // Línea de referencia de helada (0 °C) si cae en el rango
        if (frostReferenceValue != null && frostReferenceValue in minVal..maxVal) {
            val fy = mapY(frostReferenceValue)
            drawLine(
                color = Color(0xFFC62828).copy(alpha = 0.65f),
                start = Offset(padH, fy),
                end = Offset(size.width - padH, fy),
                strokeWidth = 1.4.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
            )
        }

        val primaryPoints = (0 until count).map { i -> Offset(mapX(i), mapY(primaryValues[i])) }
        val secondaryPoints = (0 until count).map { i -> Offset(mapX(i), mapY(secondaryValues[i])) }

        // Banda sombreada entre ambas líneas
        val bandPath = Path().apply {
            moveTo(primaryPoints.first().x, primaryPoints.first().y)
            for (i in 1 until count) {
                val prev = primaryPoints[i - 1]
                val curr = primaryPoints[i]
                val midX = (prev.x + curr.x) / 2f
                cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
            }
            for (i in count - 1 downTo 0) {
                if (i == count - 1) {
                    lineTo(secondaryPoints[i].x, secondaryPoints[i].y)
                } else {
                    val prev = secondaryPoints[i + 1]
                    val curr = secondaryPoints[i]
                    val midX = (prev.x + curr.x) / 2f
                    cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                }
            }
            close()
        }
        drawPath(
            path = bandPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    primaryColor.copy(alpha = 0.16f),
                    secondaryColor.copy(alpha = 0.10f)
                )
            )
        )

        fun buildSmoothPath(pts: List<Offset>): Path = Path().apply {
            moveTo(pts.first().x, pts.first().y)
            for (i in 1 until pts.size) {
                val prev = pts[i - 1]
                val curr = pts[i]
                val midX = (prev.x + curr.x) / 2f
                cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
            }
        }

        drawPath(
            path = buildSmoothPath(secondaryPoints),
            color = secondaryColor,
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
        )
        drawPath(
            path = buildSmoothPath(primaryPoints),
            color = primaryColor,
            style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
        )

        // Puntos diarios y resaltado del día seleccionado
        val sel = selectedIndex.coerceIn(0, count - 1)
        drawLine(
            color = VerdeBosqueAndino.copy(alpha = 0.25f),
            start = Offset(primaryPoints[sel].x, padV),
            end = Offset(primaryPoints[sel].x, padV + chartH),
            strokeWidth = 1.5.dp.toPx()
        )

        for (i in 0 until count) {
            val isSel = i == sel
            val r = if (isSel) 5.5.dp.toPx() else 3.2.dp.toPx()
            drawCircle(color = Color.White, radius = r + 1.5.dp.toPx(), center = primaryPoints[i])
            drawCircle(color = primaryColor, radius = r, center = primaryPoints[i])

            drawCircle(color = Color.White, radius = r + 1.5.dp.toPx(), center = secondaryPoints[i])
            drawCircle(color = secondaryColor, radius = r, center = secondaryPoints[i])
        }
    }
}

@Composable
private fun HumidityAreaBarCanvas(
    humidityValues: List<Int>,
    selectedIndex: Int,
    barColor: Color,
    accentLineColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val count = humidityValues.size
        if (count < 2) return@Canvas

        val padH = 14.dp.toPx()
        val padV = 10.dp.toPx()
        val chartW = (size.width - padH * 2).coerceAtLeast(1f)
        val chartH = (size.height - padV * 2).coerceAtLeast(1f)
        val barWidth = (chartW / (count * 1.9f)).coerceIn(10.dp.toPx(), 26.dp.toPx())

        // Línea guía de 50%
        val midY = padV + chartH * 0.5f
        drawLine(
            color = Color(0xFFDDE5DF),
            start = Offset(padH, midY),
            end = Offset(size.width - padH, midY),
            strokeWidth = 1.dp.toPx()
        )

        val points = humidityValues.mapIndexed { i, h ->
            val x = padH + (chartW * i) / (count - 1).coerceAtLeast(1)
            val norm = (h.coerceIn(0, 100) / 100f)
            val y = padV + chartH * (1f - norm)
            Offset(x, y)
        }

        val sel = selectedIndex.coerceIn(0, count - 1)
        points.forEachIndexed { i, pt ->
            val barH = (padV + chartH) - pt.y
            drawRoundRect(
                color = if (i == sel) barColor.copy(alpha = 0.55f) else barColor.copy(alpha = 0.24f),
                topLeft = Offset(pt.x - barWidth / 2f, pt.y),
                size = Size(barWidth, barH.coerceAtLeast(2f)),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
        }

        val linePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) {
                val prev = points[i - 1]
                val curr = points[i]
                val midX = (prev.x + curr.x) / 2f
                cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
            }
        }
        drawPath(
            path = linePath,
            color = accentLineColor,
            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
        )

        points.forEachIndexed { i, pt ->
            val r = if (i == sel) 5.dp.toPx() else 3.dp.toPx()
            drawCircle(color = Color.White, radius = r + 1.5.dp.toPx(), center = pt)
            drawCircle(color = accentLineColor, radius = r, center = pt)
        }
    }
}

@Composable
private fun ChartLegendItem(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(1.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium
        )
    }
}
