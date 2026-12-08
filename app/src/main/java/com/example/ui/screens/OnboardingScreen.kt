package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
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
import kotlinx.coroutines.launch

private data class OnboardingPageData(
    val badge: String,
    val title: String,
    val description: String,
    val highlight: String,
    val icon: ImageVector,
    val accentColor: Color,
    val softColor: Color,
    val imageRes: Int? = null
)

private val onboardingPages = listOf(
    OnboardingPageData(
        badge = "1 · Bienvenida",
        title = "Jark'a Yapu: Tu campo conectado en Bolivia",
        description = "Pensada para agricultores, comunidades y parceleros de los 9 departamentos. Detectamos automáticamente tu ubicación o puedes configurar tu parcela manualmente.",
        highlight = "Cobertura nacional: Departamento → Provincia → Municipio → Comunidad → Parcela.",
        icon = Icons.Filled.Agriculture,
        accentColor = VerdeBosqueAndino,
        softColor = VerdeMentaSuave,
        imageRes = R.drawable.img_altiplano_hero
    ),
    OnboardingPageData(
        badge = "2 · Sanidad Vegetal",
        title = "Diagnóstico con IA y guía en campo sin internet",
        description = "Usa tu cámara o galería para analizar síntomas de plagas y enfermedades con inteligencia artificial, o consulta fichas técnicas andinas en Modo Campo Offline.",
        highlight = "Incluye tratamientos orgánicos, químicos con carencia y prevención cultural.",
        icon = Icons.Filled.BugReport,
        accentColor = VerdeHojaCultivo,
        softColor = VerdeMentaSuave,
        imageRes = R.drawable.img_quinua_ref
    ),
    OnboardingPageData(
        badge = "3 · Clima Agrícola",
        title = "Pronóstico Open-Meteo y alertas preventivas",
        description = "Consulta el clima real de tu ubicación actual y explora otras zonas agrícolas de Bolivia debajo sin perder tus datos guardados.",
        highlight = "Recibe alertas locales de heladas, vientos fuertes o exceso de humedad en segundo plano.",
        icon = Icons.Filled.WbSunny,
        accentColor = AzulCieloNasa,
        softColor = AzulCieloSuave,
        imageRes = null
    ),
    OnboardingPageData(
        badge = "4 · Suelos Satelitales",
        title = "Conservación de suelos con NASA POWER",
        description = "Observa la humedad superficial y radicular, radiación solar y temperatura para planificar riego, siembra y prácticas de conservación.",
        highlight = "Compara tu parcela actual con cualquier otro municipio de Bolivia cuando lo necesites.",
        icon = Icons.Filled.SatelliteAlt,
        accentColor = AzulCieloNasa,
        softColor = AzulCieloSuave,
        imageRes = R.drawable.img_papa_ref
    ),
    OnboardingPageData(
        badge = "5 · Cuaderno y Reportes",
        title = "Tu Parcela, Costos y Reportes PDF sin internet",
        description = "Guarda cada diagnóstico en Mi Parcela, registra gastos de insumos y jornales en bolivianos (Bs.) y genera reportes PDF listos para compartir.",
        highlight = "Funciona de forma offline-first: tu información permanece contigo incluso sin señal.",
        icon = Icons.Filled.MenuBook,
        accentColor = TerracotaQuinua,
        softColor = DoradoSuave,
        imageRes = R.drawable.img_zanahoria_ref
    )
)

@Composable
fun OnboardingScreen(
    onFinishOnboarding: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pagerState = rememberPagerState(pageCount = { onboardingPages.size })
    val scope = rememberCoroutineScope()
    val isLastPage = pagerState.currentPage == onboardingPages.lastIndex

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(FondoTierraClara)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("onboarding_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Barra superior con indicador textual y botón Omitir
        Row(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = VerdeMentaSuave,
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = "Introducción ${pagerState.currentPage + 1}/${onboardingPages.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = VerdeBosqueAndino,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            TextButton(
                onClick = onFinishOnboarding,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("onboarding_skip_button")
            ) {
                Text(
                    text = stringResource(R.string.onboarding_skip),
                    style = MaterialTheme.typography.labelLarge,
                    color = VerdeBosqueAndino,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { pageIndex ->
            val page = onboardingPages[pageIndex]
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .testTag("onboarding_page_$pageIndex"),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.2.dp, BordeSutil),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (page.imageRes != null) {
                            Image(
                                painter = painterResource(id = page.imageRes),
                                contentDescription = page.title,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(172.dp)
                                    .clip(RoundedCornerShape(16.dp)),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(page.softColor),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = page.accentColor.copy(alpha = 0.14f),
                                    modifier = Modifier.size(84.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = page.icon,
                                            contentDescription = null,
                                            tint = page.accentColor,
                                            modifier = Modifier.size(44.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            color = page.softColor,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = page.icon,
                                    contentDescription = null,
                                    tint = page.accentColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = page.badge,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = page.accentColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Text(
                            text = page.title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = VerdeBosqueAndino,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = page.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )

                        Surface(
                            color = page.softColor.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, page.accentColor.copy(alpha = 0.28f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = page.highlight,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }

        // Indicadores y botón principal inferior
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(onboardingPages.size) { index ->
                    val selected = pagerState.currentPage == index
                    val width by animateDpAsState(
                        targetValue = if (selected) 26.dp else 8.dp,
                        label = "indicator_width"
                    )
                    val color by animateColorAsState(
                        targetValue = if (selected) VerdeBosqueAndino else DoradoAltiplano.copy(alpha = 0.45f),
                        label = "indicator_color"
                    )
                    Box(
                        modifier = Modifier
                            .height(8.dp)
                            .width(width)
                            .clip(CircleShape)
                            .background(color)
                    )
                }
            }

            Button(
                onClick = {
                    if (isLastPage) {
                        onFinishOnboarding()
                    } else {
                        scope.launch {
                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isLastPage) VerdeBosqueAndino else VerdeHojaCultivo,
                    contentColor = BlancoPuro
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag(if (isLastPage) "onboarding_start_button" else "onboarding_next_button")
            ) {
                Text(
                    text = if (isLastPage) {
                        stringResource(R.string.onboarding_start)
                    } else {
                        stringResource(R.string.onboarding_next)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!isLastPage) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
