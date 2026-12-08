package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.example.auth.AuthRepository
import com.example.auth.AuthUserProfile
import com.example.data.preferences.AppPreferencesRepository
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocationUiFlowRobolectricTest {

    @Before
    fun seedAuthenticatedSession() {
        AuthRepository.setAuthenticatedTestUserForTest(
            AuthUserProfile(
                uid = "test_user_location_flow",
                displayName = "Productor Aroma",
                email = "aroma@jarkayapu.bo"
            )
        )
        AppPreferencesRepository.setOnboardingCompletedOverrideForTest(true)
    }

    @After
    fun clearAuthenticatedSession() {
        AuthRepository.setAuthenticatedTestUserForTest(null)
        AppPreferencesRepository.setOnboardingCompletedOverrideForTest(null)
    }

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun scrollListToTag(tag: String) {
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag(tag))
    }

    private fun assertBannerContains(text: String) {
        composeRule.onNodeWithTag("active_location_banner").assertExists()
        val matches = composeRule.onAllNodes(
            hasAnyAncestor(hasTestTag("active_location_banner")) and hasText(text, substring = true)
        ).fetchSemanticsNodes()
        assertTrue(
            "Expected active_location_banner to contain '$text'",
            matches.isNotEmpty()
        )
    }

    @Test
    fun `cascade selection, manual community without GPS, and explicit Calamarca notice share across tabs`() {
        composeRule.waitForIdle()

        // 1. Verificar banner activo en Inicio y abrir selector territorial
        composeRule.onNodeWithTag("active_location_banner").assertExists()
        scrollListToTag("change_active_location_button")
        composeRule.onNodeWithTag("change_active_location_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("loc_department_selector").assertExists()
        composeRule.onNodeWithTag("loc_province_selector").assertExists()
        composeRule.onNodeWithTag("loc_municipality_selector").assertExists()

        // 2. Probar cascada dependiente: cambiar a Santa Cruz reinicia provincia y municipio
        scrollListToTag("loc_department_selector")
        composeRule.onNodeWithTag("loc_department_selector").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("loc_dept_option_santa_cruz").performScrollTo().performClick()
        composeRule.waitForIdle()
        scrollListToTag("selection_no_aroma_notice")
        composeRule.onNodeWithTag("selection_no_aroma_notice").assertIsDisplayed()

        // 3. Volver a La Paz (por defecto Aroma) y elegir Calamarca (sin fichas locales de Aroma)
        scrollListToTag("loc_department_selector")
        composeRule.onNodeWithTag("loc_department_selector").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("loc_dept_option_la_paz").performScrollTo().performClick()
        composeRule.waitForIdle()

        scrollListToTag("loc_municipality_selector")
        composeRule.onNodeWithTag("loc_municipality_selector").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("loc_mun_option_mun_lp_aroma_calamarca").performScrollTo().performClick()
        composeRule.waitForIdle()

        scrollListToTag("loc_municipality_selector")
        composeRule.onNodeWithTag("loc_municipality_selector").assertTextContains("Calamarca")
        scrollListToTag("selection_no_aroma_notice")
        composeRule.onNodeWithTag("selection_no_aroma_notice").assertIsDisplayed()

        // 4. Registrar comunidad manualmente sin requerir permiso GPS
        scrollListToTag("toggle_manual_community_button")
        composeRule.onNodeWithTag("toggle_manual_community_button").performClick()
        composeRule.waitForIdle()

        scrollListToTag("manual_community_name_input")
        composeRule.onNodeWithTag("manual_community_name_input")
            .performTextInput("Comunidad Calamarca Norte")
        composeRule.waitForIdle()

        scrollListToTag("save_manual_community_button")
        composeRule.onNodeWithTag("save_manual_community_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("manual_community_name_input").assertDoesNotExist()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Comunidad Calamarca Norte (Propia)", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        // 5. Editar nombre de parcela y guardar ubicación
        scrollListToTag("parcela_name_input")
        composeRule.onNodeWithTag("parcela_name_input")
            .performTextReplacement("Parcela Calamarca 1")
        composeRule.waitForIdle()

        scrollListToTag("save_location_button")
        composeRule.onNodeWithTag("save_location_button").performClick()

        // Esperar retorno asíncrono a Inicio tras guardar en Room
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("nav_diagnostico").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        // 6. Verificar ubicación activa compartida en Inicio y aviso explícito sin fallback a Sica Sica
        assertBannerContains("Parcela Calamarca 1")
        assertBannerContains("La Paz → Prov. Aroma → Calamarca → Comunidad Calamarca Norte")
        scrollListToTag("no_aroma_ficha_notice")
        composeRule.onNodeWithTag("no_aroma_ficha_notice").assertIsDisplayed()

        // 7. Verificar propagación hacia Clima y Cuaderno
        composeRule.onNodeWithTag("nav_clima").performClick()
        composeRule.waitForIdle()
        assertBannerContains("Parcela Calamarca 1")
        assertBannerContains("Calamarca")

        composeRule.onNodeWithTag("nav_cuaderno").performClick()
        composeRule.waitForIdle()
        assertBannerContains("Parcela Calamarca 1")
        assertBannerContains("Calamarca")
    }
}
