package com.example.auth

import android.app.Activity
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import androidx.annotation.VisibleForTesting
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class AuthUserProfile(
    val uid: String,
    val displayName: String,
    val email: String,
    val photoUrl: String? = null
)

sealed interface AuthSessionState {
    data object Checking : AuthSessionState
    data object Unauthenticated : AuthSessionState
    data class Authenticated(val user: AuthUserProfile) : AuthSessionState
}

sealed interface GoogleSignInOutcome {
    data class Success(val user: AuthUserProfile) : GoogleSignInOutcome
    data object Cancelled : GoogleSignInOutcome
    data object NoCredentialsAvailable : GoogleSignInOutcome
    data class Error(val message: String) : GoogleSignInOutcome
}

class AuthRepository private constructor(private val appContext: Context) {

    private val credentialManager: CredentialManager = CredentialManager.create(appContext)
    private val firebaseAuth: FirebaseAuth? = resolveFirebaseAuthSafely()

    private val _sessionState = MutableStateFlow(resolveInitialSessionState())
    val sessionState: StateFlow<AuthSessionState> = _sessionState.asStateFlow()

    init {
        firebaseAuth?.addAuthStateListener { auth ->
            if (testUserOverrideFlow.value != null) return@addAuthStateListener
            val current = auth.currentUser
            _sessionState.value = if (current != null) {
                AuthSessionState.Authenticated(current.toProfile())
            } else {
                AuthSessionState.Unauthenticated
            }
        }
    }

    fun refreshSessionSnapshot() {
        val overrideUser = testUserOverrideFlow.value
        if (overrideUser != null) {
            _sessionState.value = AuthSessionState.Authenticated(overrideUser)
            return
        }
        val current = firebaseAuth?.currentUser
        _sessionState.value = if (current != null) {
            AuthSessionState.Authenticated(current.toProfile())
        } else {
            AuthSessionState.Unauthenticated
        }
    }

    fun currentUserOrNull(): AuthUserProfile? =
        (sessionState.value as? AuthSessionState.Authenticated)?.user

    fun hasNetworkConnection(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    suspend fun trySilentGoogleSignIn(activity: Activity): GoogleSignInOutcome {
        val overrideUser = testUserOverrideFlow.value
        if (overrideUser != null) {
            _sessionState.value = AuthSessionState.Authenticated(overrideUser)
            return GoogleSignInOutcome.Success(overrideUser)
        }
        val auth = firebaseAuth ?: return GoogleSignInOutcome.Error("Firebase Auth no inicializado.")
        if (auth.currentUser != null) {
            val profile = auth.currentUser!!.toProfile()
            _sessionState.value = AuthSessionState.Authenticated(profile)
            return GoogleSignInOutcome.Success(profile)
        }
        if (!hasNetworkConnection()) {
            _sessionState.value = AuthSessionState.Unauthenticated
            return GoogleSignInOutcome.NoCredentialsAvailable
        }
        val serverClientId = resolveWebClientIdOrNull()
            ?: return GoogleSignInOutcome.NoCredentialsAvailable

        return try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(serverClientId)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val response = credentialManager.getCredential(activity, request)
            handleCredentialResponse(response, auth)
        } catch (_: NoCredentialException) {
            _sessionState.value = AuthSessionState.Unauthenticated
            GoogleSignInOutcome.NoCredentialsAvailable
        } catch (ce: GetCredentialCancellationException) {
            Log.w(TAG, "Inicio silencioso cancelado", ce)
            _sessionState.value = AuthSessionState.Unauthenticated
            GoogleSignInOutcome.Cancelled
        } catch (e: Exception) {
            Log.w(TAG, "No fue posible el inicio silencioso de Google", e)
            _sessionState.value = AuthSessionState.Unauthenticated
            GoogleSignInOutcome.Error(e.localizedMessage ?: "No se pudo verificar la cuenta Google.")
        }
    }

    suspend fun signInWithGoogle(activity: Activity): GoogleSignInOutcome {
        val overrideUser = testUserOverrideFlow.value
        if (overrideUser != null) {
            _sessionState.value = AuthSessionState.Authenticated(overrideUser)
            return GoogleSignInOutcome.Success(overrideUser)
        }
        if (!hasNetworkConnection()) {
            return GoogleSignInOutcome.Error(
                "Sin conexión a internet. Conéctate para iniciar sesión con tu cuenta de Google."
            )
        }
        val auth = firebaseAuth ?: return GoogleSignInOutcome.Error(
            "Servicio de autenticación no disponible en este dispositivo."
        )
        val serverClientId = resolveWebClientIdOrNull()
            ?: return GoogleSignInOutcome.Error(
                "Falta configurar el cliente OAuth de Google (default_web_client_id)."
            )

        return try {
            val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = serverClientId)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()
            val response = credentialManager.getCredential(activity, request)
            handleCredentialResponse(response, auth)
        } catch (ce: GetCredentialCancellationException) {
            Log.w(TAG, "Inicio de sesión con Google cancelado por el usuario", ce)
            GoogleSignInOutcome.Cancelled
        } catch (_: NoCredentialException) {
            GoogleSignInOutcome.NoCredentialsAvailable
        } catch (e: Exception) {
            Log.e(TAG, "Error en Google Sign-In", e)
            GoogleSignInOutcome.Error(
                e.localizedMessage ?: "No se pudo completar el inicio de sesión con Google."
            )
        }
    }

    suspend fun signOut() {
        withContext(NonCancellable) {
            val wasTestOverride = testUserOverrideFlow.value != null
            testUserOverrideFlow.value = null
            try {
                if (!wasTestOverride) {
                    withTimeoutOrNull(2_000L) {
                        credentialManager.clearCredentialState(ClearCredentialStateRequest())
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "No se pudo limpiar el estado de CredentialManager", e)
            } finally {
                runCatching { firebaseAuth?.signOut() }
                _sessionState.value = AuthSessionState.Unauthenticated
            }
        }
    }

    private suspend fun handleCredentialResponse(
        response: GetCredentialResponse,
        auth: FirebaseAuth
    ): GoogleSignInOutcome {
        val credential = response.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
            val authResult = auth.signInWithCredential(firebaseCredential).await()
            val user = authResult.user
                ?: return GoogleSignInOutcome.Error("No se obtuvo el perfil de usuario de Google.")
            val profile = user.toProfile()
            _sessionState.value = AuthSessionState.Authenticated(profile)
            return GoogleSignInOutcome.Success(profile)
        }
        return GoogleSignInOutcome.Error("Credencial de Google no reconocida.")
    }

    private fun resolveFirebaseAuthSafely(): FirebaseAuth? = runCatching {
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            FirebaseApp.initializeApp(appContext)
        }
        Firebase.auth
    }.getOrNull()

    private fun resolveInitialSessionState(): AuthSessionState {
        testUserOverrideFlow.value?.let { return AuthSessionState.Authenticated(it) }
        val current = firebaseAuth?.currentUser
        return if (current != null) {
            AuthSessionState.Authenticated(current.toProfile())
        } else {
            AuthSessionState.Unauthenticated
        }
    }

    private fun resolveWebClientIdOrNull(): String? = runCatching {
        val resId = appContext.resources.getIdentifier(
            "default_web_client_id",
            "string",
            appContext.packageName
        )
        if (resId == 0) null else appContext.getString(resId).takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun FirebaseUser.toProfile(): AuthUserProfile = AuthUserProfile(
        uid = uid,
        displayName = displayName?.takeIf { it.isNotBlank() }
            ?: email?.substringBefore('@')?.replaceFirstChar { it.uppercase() }
            ?: "Agricultor Jark'a Yapu",
        email = email.orEmpty(),
        photoUrl = photoUrl?.toString()
    )

    companion object {
        private const val TAG = "JarkaAuth"

        @Volatile
        private var INSTANCE: AuthRepository? = null

        private val testUserOverrideFlow = MutableStateFlow<AuthUserProfile?>(null)

        @VisibleForTesting
        internal fun setAuthenticatedTestUserForTest(user: AuthUserProfile?) {
            testUserOverrideFlow.value = user
            INSTANCE?.refreshSessionSnapshot()
        }

        fun getInstance(context: Context): AuthRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AuthRepository(context.applicationContext).also {
                    INSTANCE = it
                }
            }
        }
    }
}
