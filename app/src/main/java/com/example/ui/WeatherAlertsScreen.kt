package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AgriculturalLocation
import com.example.model.AgroAlertRiskLevel
import com.example.model.AgroAlertType
import com.example.model.AgroClimateAlert
import com.example.model.Municipality
import com.example.model.UrgencyLevel
import com.example.model.WeatherAlert
import com.example.model.WeatherUiState
import com.example.ui.components.ActiveLocationBanner
import com.example.ui.components.UrgencyPill
import com.example.ui.theme.AzulCieloNasa
import com.example.ui.theme.AzulCieloSuave
import com.example.ui.theme.BlancoPuro
import com.example.ui.theme.BordeSutil
import com.example.ui.theme.DoradoAltiplano
import com.example.ui.theme.DoradoSuave
import com.example.ui.theme.UrgenciaAmbar
import com.example.ui.theme.UrgenciaAmbarFondo
import com.example.ui.theme.UrgenciaRojo
import com.example.ui.theme.UrgenciaRojoFondo
import com.example.ui.theme.UrgenciaVerde
import com.example.ui.theme.UrgenciaVerdeFondo
import com.example.ui.theme.VerdeBosqueAndino
import com.example.ui.theme.VerdeMentaSuave

/**
 * Material histórico de referencia didáctica para la Provincia Aroma (no es pronóstico en vivo
 * ni sustituye a Open-Meteo ni al caché Room). Se conserva únicamente como referencia documental.
 */
@Deprecated("Solo material de demostración histórica de Aroma; usar WeatherRepository / Open-Meteo en producción.")
object OfflineWeatherMockCache {

    val historicalDemoAlertsByMunicipality: Map<Municipality, List<WeatherAlert>> = mapOf(
        Municipality.SICA_SICA to listOf(
            WeatherAlert(
                id = "demo_sica_helada_01",
                municipality = Municipality.SICA_SICA,
                title = "Referencia histórica: Helada nocturna (-2 °C)",
                hazardType = "Helada (Demo histórica)",
                riskLevel = UrgencyLevel.ALTO,
                windowLabel = "Material histórico Altiplano",
                minTempC = -2,
                windKmh = 24,
                rainProbabilityPct = 35,
                detail = "Caso de referencia histórica en pampas abiertas de Sica Sica para capacitación en campo.",
                cropRecommendation = "Quinua y Papa: revisar el pronóstico real Open-Meteo antes de aplicar medidas térmicas."
            )
        )
    )
}

@Composable
fun WeatherAlertsScreen(
    weatherUiState: WeatherUiState,
    activeLocation: AgriculturalLocation? = null,
    onRefreshWeather: () -> Unit = {},
    onChangeLocation: () -> Unit = {}
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (activeLocation != null) {
            item {
                ActiveLocationBanner(
                    location = activeLocation,
                    onChangeLocation = onChangeLocation
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Alertas Agroclimáticas · Open-Meteo",
                    style = MaterialTheme.typography.headlineSmall,
                    color = VerdeBosqueAndino,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Evaluación orientativa calculada por Jark'a Yapu (no sustituye alertas oficiales del SENAMHI).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        when (weatherUiState) {
            is WeatherUiState.Loading -> {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = BlancoPuro)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = AzulCieloNasa, modifier = Modifier.size(26.dp))
                            Text("Evaluando pronóstico real Open-Meteo...", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            is WeatherUiState.Empty -> {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = DoradoSuave),
                        border = BorderStroke(1.dp, DoradoAltiplano)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.CloudOff, contentDescription = null)
                                Text("Sin caché meteorológico guardado", fontWeight = FontWeight.Bold)
                            }
                            Text(weatherUiState.message, style = MaterialTheme.typography.bodyMedium)
                            OutlinedButton(onClick = onRefreshWeather, modifier = Modifier.heightIn(min = 48.dp)) {
                                Icon(Icons.Filled.Refresh, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Consultar Open-Meteo")
                            }
                        }
                    }
                }
            }

            is WeatherUiState.Error -> {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = UrgenciaRojoFondo),
                        border = BorderStroke(1.dp, UrgenciaRojo)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = UrgenciaRojo)
                                Text("Error de red o servicio", color = UrgenciaRojo, fontWeight = FontWeight.Bold)
                            }
                            Text(weatherUiState.message, style = MaterialTheme.typography.bodyMedium)
                            Button(
                                onClick = onRefreshWeather,
                                colors = ButtonDefaults.buttonColors(containerColor = VerdeBosqueAndino),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Reintentar")
                            }
                        }
                    }
                }
            }

            is WeatherUiState.Cached -> {
                item {
                    Surface(
                        color = if (weatherUiState.isExpired) UrgenciaAmbarFondo else DoradoSuave,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (weatherUiState.isExpired) UrgenciaAmbar else DoradoAltiplano),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (weatherUiState.isExpired) {
                                "Mostrando caché local VENCIDO (hace ${weatherUiState.cacheAgeMinutes} min). Actualiza al recuperar señal."
                            } else {
                                "Mostrando caché local guardado hace ${weatherUiState.cacheAgeMinutes} min."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                items(weatherUiState.alerts, key = { it.id }) { alert ->
                    RealAgroAlertItemCard(alert = alert)
                }
            }

            is WeatherUiState.Success -> {
                item {
                    Surface(
                        color = AzulCieloSuave,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Fuente en vivo: ${weatherUiState.forecast.sourceName} · ${weatherUiState.forecast.fullLocationHierarchy()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = AzulCieloNasa,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                items(weatherUiState.alerts, key = { it.id }) { alert ->
                    RealAgroAlertItemCard(alert = alert)
                }
            }
        }
    }
}

@Composable
private fun RealAgroAlertItemCard(alert: AgroClimateAlert) {
    val icon = when (alert.type) {
        AgroAlertType.HELADA -> Icons.Filled.AcUnit
        AgroAlertType.VIENTO_FUERTE -> Icons.Filled.Air
        AgroAlertType.LLUVIA -> Icons.Filled.Umbrella
        AgroAlertType.TEMPERATURA_ELEVADA -> Icons.Filled.WbSunny
        AgroAlertType.LABORES_DESFAVORABLES -> Icons.Filled.Warning
        AgroAlertType.DEFICIT_HIDRICO -> Icons.Filled.WaterDrop
    }
    val tint = when (alert.riskLevel) {
        AgroAlertRiskLevel.CRITICO, AgroAlertRiskLevel.ALTO -> UrgenciaRojo
        AgroAlertRiskLevel.MODERADO -> UrgenciaAmbar
        AgroAlertRiskLevel.BAJO -> UrgenciaVerde
    }
    val bg = when (alert.riskLevel) {
        AgroAlertRiskLevel.CRITICO, AgroAlertRiskLevel.ALTO -> UrgenciaRojoFondo
        AgroAlertRiskLevel.MODERADO -> UrgenciaAmbarFondo
        AgroAlertRiskLevel.BAJO -> UrgenciaVerdeFondo
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("weather_alert_card_${alert.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                UrgencyPill(urgency = alert.riskLevel.toUrgencyLevel())
                Text(
                    text = alert.dateTimeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(icon, contentDescription = alert.type.displayName, tint = tint)
                Text(
                    text = "${alert.type.displayName} (${alert.riskLevel.label})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Surface(color = bg, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${alert.meteorologicalVariable}: ${alert.forecastedValue}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Umbral: ${alert.appliedThreshold}",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
            Text(text = alert.explanation, style = MaterialTheme.typography.bodyMedium)
            Surface(
                color = VerdeMentaSuave.copy(alpha = 0.65f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Recomendación preventiva: ${alert.preventiveRecommendation}",
                    style = MaterialTheme.typography.bodySmall,
                    color = VerdeBosqueAndino,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
    }
}
