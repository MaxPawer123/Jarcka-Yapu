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
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AgriculturalLocation
import com.example.model.DiagnosisResult
import com.example.model.Municipality
import com.example.model.UrgencyLevel
import com.example.ui.screens.toDiagnosisModel
import com.example.ui.theme.AzulCieloNasa
import com.example.ui.theme.AzulCieloSuave
import com.example.ui.theme.BordeSutil
import com.example.ui.theme.DoradoAltiplano
import com.example.ui.theme.DoradoSuave
import com.example.ui.theme.TerracotaQuinua
import com.example.ui.theme.UrgenciaAmbar
import com.example.ui.theme.UrgenciaAmbarFondo
import com.example.ui.theme.UrgenciaRojo
import com.example.ui.theme.UrgenciaRojoFondo
import com.example.ui.theme.UrgenciaVerde
import com.example.ui.theme.UrgenciaVerdeFondo
import com.example.ui.theme.VerdeBosqueAndino
import com.example.ui.theme.VerdeHojaCultivo
import com.example.ui.theme.VerdeMentaSuave

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InlineAiDiagnosisResultCard(
    result: DiagnosisResult,
    municipality: Municipality,
    onSaveToParcela: (DiagnosisResult) -> Unit,
    onGeneratePdf: (DiagnosisResult) -> Unit,
    onOpenFullScreen: (DiagnosisResult) -> Unit,
    modifier: Modifier = Modifier,
    activeLocation: AgriculturalLocation? = null,
    realCrossClimateAlert: String? = null
) {
    val context = LocalContext.current
    val locationLabel = activeLocation?.let {
        if (it.communityName.isNotBlank()) "${it.municipalityName} · ${it.communityName}"
        else "${it.municipalityName}, ${it.departmentName}"
    } ?: municipality.displayName
    var treatmentTab by remember(result.id) { mutableIntStateOf(0) }

    val urgencyBg = when (result.urgency) {
        UrgencyLevel.ALTO -> UrgenciaRojoFondo
        UrgencyLevel.MEDIO -> UrgenciaAmbarFondo
        UrgencyLevel.BAJO -> UrgenciaVerdeFondo
    }
    val urgencyFg = when (result.urgency) {
        UrgencyLevel.ALTO -> UrgenciaRojo
        UrgencyLevel.MEDIO -> UrgenciaAmbar
        UrgencyLevel.BAJO -> UrgenciaVerde
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("inline_ai_result_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, VerdeBosqueAndino.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Encabezado de respuesta (responsive: evita colapso vertical del badge UrgencyPill)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = VerdeBosqueAndino,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Respuesta del Diagnóstico IA",
                        style = MaterialTheme.typography.titleMedium,
                        color = VerdeBosqueAndino,
                        fontWeight = FontWeight.Bold
                    )
                }
                UrgencyPill(urgency = result.urgency)
            }

            HorizontalDivider(color = BordeSutil)

            // BLOQUE 1: IDENTIFICACIÓN
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "1. IDENTIFICACIÓN",
                    style = MaterialTheme.typography.labelMedium,
                    color = AzulCieloNasa,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(color = VerdeMentaSuave, shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = result.cropDisplayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = VerdeBosqueAndino,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    CategoryBadge(category = result.category)
                }
                Text(
                    text = result.commonName,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Nombre local: ${result.localName}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TerracotaQuinua,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = result.scientificName,
                    style = MaterialTheme.typography.bodySmall,
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.size(2.dp))
                Text(
                    text = "Síntomas observados en tu foto:",
                    style = MaterialTheme.typography.labelMedium,
                    color = VerdeBosqueAndino,
                    fontWeight = FontWeight.SemiBold
                )
                result.keySymptoms.forEach { symptom ->
                    Text(
                        text = "• $symptom",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // BLOQUE 2: URGENCIA E IMPACTO
            Surface(
                color = urgencyBg,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, urgencyFg.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = null,
                            tint = urgencyFg,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "2. URGENCIA (${result.urgency.label})",
                            style = MaterialTheme.typography.labelMedium,
                            color = urgencyFg,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = result.harvestImpactAlert,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // BLOQUE 3: TRATAMIENTO (ORGÁNICO Y QUÍMICO)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "3. TRATAMIENTO (MOCHILA 20 L)",
                    style = MaterialTheme.typography.labelMedium,
                    color = VerdeBosqueAndino,
                    fontWeight = FontWeight.Bold
                )
                TabRow(
                    selectedTabIndex = treatmentTab,
                    containerColor = VerdeMentaSuave.copy(alpha = 0.45f),
                    contentColor = VerdeBosqueAndino
                ) {
                    Tab(
                        selected = treatmentTab == 0,
                        onClick = { treatmentTab = 0 },
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.Eco, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("Orgánico", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    )
                    Tab(
                        selected = treatmentTab == 1,
                        onClick = { treatmentTab = 1 },
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.Science, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("Químico", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    )
                }

                if (treatmentTab == 0) {
                    Surface(
                        color = VerdeMentaSuave.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = result.organicTreatment.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = VerdeBosqueAndino,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Ingredientes:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            result.organicTreatment.ingredients.forEach { ing ->
                                Text("• $ing", style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                text = "Preparación:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            result.organicTreatment.preparationSteps.forEachIndexed { idx, step ->
                                Text("${idx + 1}. $step", style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                text = "Aplicación: ${result.organicTreatment.applicationGuide}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = VerdeHojaCultivo,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                } else {
                    Surface(
                        color = DoradoSuave.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Principio activo: ${result.chemicalTreatment.activeIngredient}",
                                style = MaterialTheme.typography.titleSmall,
                                color = TerracotaQuinua,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Dosis: ${result.chemicalTreatment.dosagePer20L}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "Frecuencia: ${result.chemicalTreatment.frequency}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "Carencia antes de cosecha: ${result.chemicalTreatment.preHarvestDays} días",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = UrgenciaRojo
                            )
                            Text(
                                text = "Seguridad: ${result.chemicalTreatment.safetyNote}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            // BLOQUE 4: PREVENCIÓN CULTURAL
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Spa,
                            contentDescription = null,
                            tint = VerdeHojaCultivo,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "4. PREVENCIÓN CULTURAL (SIN COSTO)",
                            style = MaterialTheme.typography.labelMedium,
                            color = VerdeBosqueAndino,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    result.culturalPrevention.forEach { tip ->
                        Text("• $tip", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            // BLOQUE 5: ECOSISTEMA Y CLIMA CRUZADO
            Surface(
                color = AzulCieloSuave,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, AzulCieloNasa.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WbSunny,
                            contentDescription = null,
                            tint = AzulCieloNasa,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "5. ECOSISTEMA Y CLIMA ($locationLabel)",
                            style = MaterialTheme.typography.labelMedium,
                            color = AzulCieloNasa,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    val block5AlertText = if (!realCrossClimateAlert.isNullOrBlank()) {
                        "$realCrossClimateAlert\n${result.defaultCrossClimateAlert}"
                    } else {
                        result.defaultCrossClimateAlert
                    }
                    Text(
                        text = block5AlertText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // ACCIONES RÁPIDAS DEL RESULTADO
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onSaveToParcela(result) },
                    colors = ButtonDefaults.buttonColors(containerColor = VerdeBosqueAndino),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("inline_save_parcela_button")
                ) {
                    Icon(Icons.Filled.BookmarkAdded, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Guardar", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { onGeneratePdf(result) },
                    border = BorderStroke(1.2.dp, AzulCieloNasa),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("inline_pdf_button")
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, tint = AzulCieloNasa, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("PDF", color = AzulCieloNasa, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val model = result.toDiagnosisModel(
                            municipality = municipality,
                            parcelaName = activeLocation?.parcelaName ?: "Parcela ${municipality.displayName}",
                            climateCrossAlert = realCrossClimateAlert,
                            activeLocation = activeLocation
                        )
                        shareDiagnosisViaWhatsApp(context, model)
                    },
                    border = BorderStroke(1.dp, VerdeHojaCultivo),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, tint = VerdeBosqueAndino, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("WhatsApp", color = VerdeBosqueAndino, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { onOpenFullScreen(result) },
                    border = BorderStroke(1.dp, DoradoAltiplano),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.OpenInFull, contentDescription = null, tint = TerracotaQuinua, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Vista completa", color = TerracotaQuinua, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
