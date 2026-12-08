package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AgriculturalLocation
import com.example.model.AutoLocationStatus
import com.example.model.CoordinateSource
import com.example.ui.theme.AzulCieloNasa
import com.example.ui.theme.AzulCieloSuave
import com.example.ui.theme.BlancoPuro
import com.example.ui.theme.BordeSutil
import com.example.ui.theme.DoradoAltiplano
import com.example.ui.theme.DoradoSuave
import com.example.ui.theme.FondoTierraClara
import com.example.ui.theme.TerracotaQuinua
import com.example.ui.theme.VerdeBosqueAndino
import com.example.ui.theme.VerdeHojaCultivo
import com.example.ui.theme.VerdeMentaSuave
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActiveLocationBanner(
    location: AgriculturalLocation,
    onChangeLocation: () -> Unit,
    modifier: Modifier = Modifier,
    autoLocationStatus: AutoLocationStatus? = null,
    onRefreshGps: (() -> Unit)? = null
) {
    val isGpsActive = location.coordinateSource == CoordinateSource.GPS_DEVICE

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("active_location_banner"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = BlancoPuro),
        border = BorderStroke(1.2.dp, VerdeHojaCultivo.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Encabezado limpio sin compresión horizontal
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isGpsActive) Icons.Filled.MyLocation else Icons.Filled.LocationOn,
                        contentDescription = "Ubicación agrícola activa",
                        tint = if (isGpsActive) AzulCieloNasa else TerracotaQuinua,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = location.parcelaName.ifBlank { "Parcela ${location.municipalityName}" },
                        style = MaterialTheme.typography.titleSmall,
                        color = VerdeBosqueAndino,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    color = if (isGpsActive) VerdeMentaSuave else FondoTierraClara,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isGpsActive) VerdeHojaCultivo.copy(alpha = 0.45f) else BordeSutil
                    )
                ) {
                    Text(
                        text = if (isGpsActive) "GPS automático" else location.coordinateSource.displayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isGpsActive) VerdeBosqueAndino else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Jerarquía territorial a ancho completo
            Text(
                text = location.hierarchyLine(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!location.ecologicalRegion.isNullOrBlank()) {
                    Surface(
                        color = VerdeMentaSuave,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = location.ecologicalRegion,
                            style = MaterialTheme.typography.labelSmall,
                            color = VerdeBosqueAndino,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                Surface(
                    color = AzulCieloSuave,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = location.formattedCoordinates(),
                        style = MaterialTheme.typography.labelSmall,
                        color = AzulCieloNasa,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Estado transparente de detección automática GPS si aplica
            when (autoLocationStatus) {
                is AutoLocationStatus.Detecting -> {
                    Text(
                        text = "Detectando ubicación actual del dispositivo...",
                        style = MaterialTheme.typography.labelSmall,
                        color = AzulCieloNasa
                    )
                }
                is AutoLocationStatus.OutsideBolivia -> {
                    Text(
                        text = String.format(
                            Locale.US,
                            "GPS detectado fuera de Bolivia (%.2f°, %.2f°). Se mantiene tu parcela boliviana activa.",
                            autoLocationStatus.latitude,
                            autoLocationStatus.longitude
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF7A4D00)
                    )
                }
                is AutoLocationStatus.UnavailableFallback -> {
                    Text(
                        text = autoLocationStatus.reason,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                else -> Unit
            }

            // Botones de acción distribuidos sin compresión
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onChangeLocation,
                    border = BorderStroke(1.2.dp, VerdeBosqueAndino),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("change_active_location_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.EditLocationAlt,
                        contentDescription = null,
                        tint = VerdeBosqueAndino,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Cambiar parcela",
                        color = VerdeBosqueAndino,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                if (onRefreshGps != null) {
                    OutlinedButton(
                        onClick = onRefreshGps,
                        border = BorderStroke(1.2.dp, AzulCieloNasa),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("refresh_auto_gps_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GpsFixed,
                            contentDescription = null,
                            tint = AzulCieloNasa,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Usar mi GPS",
                            color = AzulCieloNasa,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LocalAromaCoverageNotice(
    location: AgriculturalLocation,
    modifier: Modifier = Modifier
) {
    if (location.hasLocalAromaFicha) return

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("no_aroma_ficha_notice"),
        color = DoradoSuave,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.2.dp, DoradoAltiplano)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = "Aviso de cobertura agronómica",
                tint = Color(0xFF7A4D00),
                modifier = Modifier.size(20.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Sin ficha agronómica local de Aroma para ${location.municipalityName}",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color(0xFF7A4D00),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.location_no_aroma_ficha_notice),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
