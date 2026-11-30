package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import com.example.data.LocalAgronomyDataset
import com.example.model.ConnectivityMode
import com.example.model.Municipality
import com.example.model.ScanUiState
import com.example.ui.screens.DiagnosisScreen
import com.example.ui.theme.JarkaYapuTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class InlineAiResultRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `ai scan success displays complete 5-block response below farmer note`() {
        val sampleResult = LocalAgronomyDataset.localPestsAndDiseases.first()
            .copy(id = "ai_test_quinua", isFromCloudAi = true)

        composeRule.setContent {
            JarkaYapuTheme(darkTheme = false) {
                DiagnosisScreen(
                    connectivityMode = ConnectivityMode.ONLINE_NUBE,
                    selectedMunicipality = Municipality.SICA_SICA,
                    selectedInputTab = 1,
                    selectedCropFilter = null,
                    selectedSymptomTag = null,
                    filteredDiagnoses = LocalAgronomyDataset.localPestsAndDiseases,
                    selectedPhotoUri = null,
                    farmerNote = "Chinche en panoja de quinua",
                    scanUiState = ScanUiState.Success(sampleResult),
                    onSelectInputTab = {},
                    onSelectCropFilter = {},
                    onSelectSymptomTag = {},
                    onClearFilters = {},
                    onOpenDiagnosis = {},
                    onEnableOnlineMode = {},
                    onOpenCamera = {},
                    onPhotoSelected = {},
                    onFarmerNoteChange = {},
                    onAnalyzePhoto = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("farmer_note_input").assertExists()
        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("inline_ai_result_card"))
        composeRule.onNodeWithTag("inline_ai_result_card").assertIsDisplayed()
        composeRule.onNodeWithText("1. IDENTIFICACIÓN", substring = true).assertExists()
        composeRule.onNodeWithText("2. URGENCIA", substring = true).assertExists()
        composeRule.onNodeWithText("3. TRATAMIENTO", substring = true).assertExists()
        composeRule.onNodeWithText("4. PREVENCIÓN CULTURAL", substring = true).assertExists()
        composeRule.onNodeWithText("5. ECOSISTEMA Y CLIMA", substring = true).assertExists()
        composeRule.onNodeWithTag("inline_save_parcela_button").assertExists()
        composeRule.onNodeWithTag("inline_pdf_button").assertExists()
    }
}
