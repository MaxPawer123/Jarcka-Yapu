package com.example.viewmodel

import android.app.Activity
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.auth.AuthRepository
import com.example.auth.AuthSessionState
import com.example.auth.AuthUserProfile
import com.example.auth.GoogleSignInOutcome
import com.example.data.preferences.AppPreferencesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppEntryDestination {
    SPLASH,
    LOGIN,
    ONBOARDING,
    MAIN
}

data class AuthUiState(
    val isSigningIn: Boolean = false,
    val isOffline: Boolean = false,
    val errorMessage: String? = null,
    val statusNotice: String? = null
)

class AuthViewModel(application: Application) : AndroidViewModel(application) {

    private val authRepository = AuthRepository.getInstance(application)
    private val preferencesRepository = AppPreferencesRepository.getInstance(application)

    val sessionState: StateFlow<AuthSessionState> = authRepository.sessionState

    val onboardingCompleted: StateFlow<Boolean?> = preferencesRepository.onboardingCompletedFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = null
        )

    private val _splashFinished = MutableStateFlow(false)

    val entryDestination: StateFlow<AppEntryDestination> = combine(
        _splashFinished,
        sessionState,
        onboardingCompleted
    ) { splashDone, session, onboardingDone ->
        if (!splashDone || session is AuthSessionState.Checking || onboardingDone == null) {
            AppEntryDestination.SPLASH
        } else {
            when (session) {
                is AuthSessionState.Authenticated -> {
                    if (onboardingDone) AppEntryDestination.MAIN else AppEntryDestination.ONBOARDING
                }
                is AuthSessionState.Unauthenticated -> AppEntryDestination.LOGIN
                is AuthSessionState.Checking -> AppEntryDestination.SPLASH
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AppEntryDestination.SPLASH
    )

    private val _authUiState = MutableStateFlow(
        AuthUiState(isOffline = !authRepository.hasNetworkConnection())
    )
    val authUiState: StateFlow<AuthUiState> = _authUiState.asStateFlow()

    private val _showProfileSheet = MutableStateFlow(false)
    val showProfileSheet: StateFlow<Boolean> = _showProfileSheet.asStateFlow()

    private var attemptedSilentCheck = false

    fun initializeEntry(activity: Activity? = null) {
        authRepository.refreshSessionSnapshot()
        _authUiState.update { it.copy(isOffline = !authRepository.hasNetworkConnection()) }

        val currentSession = authRepository.sessionState.value
        if (currentSession is AuthSessionState.Authenticated) {
            _splashFinished.value = true
            return
        }

        if (activity != null && !attemptedSilentCheck && authRepository.hasNetworkConnection()) {
            attemptedSilentCheck = true
            viewModelScope.launch {
                authRepository.trySilentGoogleSignIn(activity)
                _splashFinished.value = true
            }
        } else {
            _splashFinished.value = true
        }
    }

    fun refreshConnectivityBanner() {
        _authUiState.update { it.copy(isOffline = !authRepository.hasNetworkConnection()) }
    }

    fun signInWithGoogle(activity: Activity) {
        if (_authUiState.value.isSigningIn) return
        val online = authRepository.hasNetworkConnection()
        _authUiState.update {
            it.copy(
                isSigningIn = true,
                isOffline = !online,
                errorMessage = null,
                statusNotice = null
            )
        }
        viewModelScope.launch {
            when (val outcome = authRepository.signInWithGoogle(activity)) {
                is GoogleSignInOutcome.Success -> {
                    _authUiState.update {
                        it.copy(
                            isSigningIn = false,
                            errorMessage = null,
                            statusNotice = null
                        )
                    }
                }
                is GoogleSignInOutcome.Cancelled -> {
                    _authUiState.update {
                        it.copy(
                            isSigningIn = false,
                            errorMessage = null,
                            statusNotice = "Inicio de sesión cancelado. Toca 'Continuar con Google' cuando desees ingresar."
                        )
                    }
                }
                is GoogleSignInOutcome.NoCredentialsAvailable -> {
                    _authUiState.update {
                        it.copy(
                            isSigningIn = false,
                            errorMessage = "No se encontró una cuenta de Google configurada en este dispositivo. Agrega una cuenta en Ajustes e intenta de nuevo."
                        )
                    }
                }
                is GoogleSignInOutcome.Error -> {
                    _authUiState.update {
                        it.copy(
                            isSigningIn = false,
                            errorMessage = outcome.message
                        )
                    }
                }
            }
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            preferencesRepository.setOnboardingCompleted(true)
        }
    }

    fun replayOnboarding() {
        _showProfileSheet.value = false
        viewModelScope.launch {
            preferencesRepository.setOnboardingCompleted(false)
        }
    }

    fun openProfileSheet() {
        _showProfileSheet.value = true
    }

    fun dismissProfileSheet() {
        _showProfileSheet.value = false
    }

    fun signOut() {
        _showProfileSheet.value = false
        viewModelScope.launch {
            authRepository.signOut()
            _authUiState.update {
                AuthUiState(isOffline = !authRepository.hasNetworkConnection())
            }
        }
    }

    fun currentUser(): AuthUserProfile? = authRepository.currentUserOrNull()
}
