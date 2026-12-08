package com.example

import android.Manifest
import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.auth.AuthRepository
import com.example.auth.AuthUserProfile
import com.example.data.preferences.AppPreferencesRepository
import com.example.data.repository.LocationRepository
import com.example.location.DeviceCoordinates
import com.example.location.DeviceLocationService
import com.example.model.AutoLocationStatus
import com.example.model.CoordinateSource
import com.example.viewmodel.SoilViewModel
import com.example.viewmodel.WeatherViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthOnboardingAutoLocationRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun resetOverridesBefore() {
        AuthRepository.setAuthenticatedTestUserForTest(null)
        AppPreferencesRepository.setOnboardingCompletedOverrideForTest(null)
        DeviceLocationService.setTestCoordinatesOverride(null)
    }

    @After
    fun resetOverridesAfter() {
        AuthRepository.setAuthenticatedTestUserForTest(null)
        AppPreferencesRepository.setOnboardingCompletedOverrideForTest(null)
        DeviceLocationService.setTestCoordinatesOverride(null)
    }

    @Test
    fun `unauthenticated user sees LoginScreen and 1-click Google login leads to Onboarding then Main and Profile`() {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("login_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("google_signin_button").performScrollTo().assertIsDisplayed()

        // Simular login exitoso (offline-capable una vez autenticado) con onboarding pendiente
        AppPreferencesRepository.setOnboardingCompletedOverrideForTest(false)
        AuthRepository.setAuthenticatedTestUserForTest(
            AuthUserProfile(
                uid = "uid_bolivia_1",
                displayName = "Juana Mamani",
                email = "juana.mamani@campo.bo"
            )
        )

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("onboarding_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("onboarding_page_0").assertExists()

        // Avanzar hasta la última página (página 4) con el botón Siguiente
        repeat(4) {
            composeRule.onNodeWithTag("onboarding_next_button").performClick()
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithTag("onboarding_page_4").assertExists()
        composeRule.onNodeWithTag("onboarding_start_button").assertIsDisplayed().performClick()

        // Entrar a Main y abrir perfil
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("nav_diagnostico").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("topbar_profile_button").assertIsDisplayed().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("user_profile_sheet").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("profile_display_name").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Juana Mamani").assertIsDisplayed()
        composeRule.onNodeWithText("juana.mamani@campo.bo").assertIsDisplayed()

        // Probar "Ver introducción nuevamente" -> vuelve al onboarding
        composeRule.onNodeWithTag("profile_replay_onboarding_button").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("onboarding_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("onboarding_skip_button").performClick()

        // Volver a Main y probar Cerrar sesión -> regresa a LoginScreen
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("topbar_profile_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("topbar_profile_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("profile_sign_out_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("profile_sign_out_button").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("login_screen").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `auto location resolves Bolivian coordinates to nearest municipality and ignores out-of-Bolivia GPS`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = context.applicationContext as Application
        Shadows.shadowOf(app).grantPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )

        val locationRepo = LocationRepository.getInstance(context)

        // Coordenadas reales de Cercado / Cochabamba (-17.3935, -66.1570)
        DeviceLocationService.setTestCoordinatesOverride(
            DeviceCoordinates(latitude = -17.3935, longitude = -66.1570, altitudeMeters = 2560)
        )
        val statusCochabamba = locationRepo.tryAutoDetectDeviceLocation(forceRefresh = true)
        assertTrue(
            "Se esperaba AutoLocationStatus.SyncedGps pero fue $statusCochabamba",
            statusCochabamba is AutoLocationStatus.SyncedGps
        )
        val activeAfterCba = locationRepo.activeLocation.value
        assertEquals("cochabamba", activeAfterCba.departmentId)
        assertEquals(CoordinateSource.GPS_DEVICE, activeAfterCba.coordinateSource)
        assertEquals(-17.3935, activeAfterCba.latitude, 0.001)

        // Coordenadas de Santa Cruz de la Sierra (-17.7833, -63.1821)
        DeviceLocationService.setTestCoordinatesOverride(
            DeviceCoordinates(latitude = -17.7833, longitude = -63.1821, altitudeMeters = 416)
        )
        val statusSantaCruz = locationRepo.tryAutoDetectDeviceLocation(forceRefresh = true)
        assertTrue(statusSantaCruz is AutoLocationStatus.SyncedGps)
        val activeAfterScz = locationRepo.activeLocation.value
        assertEquals("santa_cruz", activeAfterScz.departmentId)
        assertEquals(CoordinateSource.GPS_DEVICE, activeAfterScz.coordinateSource)

        // Coordenadas fuera de Bolivia (p.ej. emulador en Mountain View 37.4220, -122.0840)
        DeviceLocationService.setTestCoordinatesOverride(
            DeviceCoordinates(latitude = 37.4220, longitude = -122.0840, altitudeMeters = 10)
        )
        val statusOutside = locationRepo.tryAutoDetectDeviceLocation(forceRefresh = true)
        assertTrue(
            "Se esperaba OutsideBolivia pero fue $statusOutside",
            statusOutside is AutoLocationStatus.OutsideBolivia
        )
        // La ubicación activa NO debe corromperse con coordenadas de EE.UU.
        assertEquals("santa_cruz", locationRepo.activeLocation.value.departmentId)
    }

    @Test
    fun `climate and soil Bloque 2 exploration does not overwrite global activeLocation unless adopted`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = context.applicationContext as Application
        val locationRepo = LocationRepository.getInstance(context)
        val initialLoc = locationRepo.ensureInitialized()

        val weatherVm = WeatherViewModel(app)
        val soilVm = SoilViewModel(app)

        // Consultar otro departamento en Bloque 2 de Clima (Santa Cruz)
        weatherVm.selectExploreDepartment("santa_cruz")
        weatherVm.consultExploredWeather(forceRefresh = false)
        assertNotNull(weatherVm.exploredLocation.value)
        assertEquals("santa_cruz", weatherVm.exploredLocation.value?.departmentId)
        // Ubicación global activa NO cambió
        assertEquals(initialLoc.id, locationRepo.activeLocation.value.id)
        assertEquals(initialLoc.departmentId, locationRepo.activeLocation.value.departmentId)

        // Consultar otra ubicación en Bloque 2 de Suelos (La Paz)
        soilVm.selectExploreDepartment("la_paz")
        soilVm.consultExploredSoil(forceRefresh = false)
        assertNotNull(soilVm.exploredLocation.value)
        assertEquals("la_paz", soilVm.exploredLocation.value?.departmentId)
        assertEquals(initialLoc.id, locationRepo.activeLocation.value.id)

        // Sólo al adoptar explícitamente se actualiza activeLocation
        weatherVm.adoptExploredAsActiveLocation()
        val deadline = System.currentTimeMillis() + 3_000
        while (locationRepo.activeLocation.value.departmentId != "santa_cruz" && System.currentTimeMillis() < deadline) {
            kotlinx.coroutines.delay(30)
        }
        assertEquals("santa_cruz", locationRepo.activeLocation.value.departmentId)
        assertTrue(locationRepo.savedLocations.first().any { it.departmentId == "santa_cruz" })
    }
}
