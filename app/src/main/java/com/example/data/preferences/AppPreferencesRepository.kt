package com.example.data.preferences

import android.content.Context
import androidx.annotation.VisibleForTesting
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import java.io.IOException

private val Context.jarkaDataStore: DataStore<Preferences> by preferencesDataStore(name = "jarka_yapu_datastore")

class AppPreferencesRepository private constructor(private val context: Context) {

    private val keyOnboardingCompleted = booleanPreferencesKey("onboarding_completed")
    private val keyAutoLocationRequested = booleanPreferencesKey("auto_location_prompted_once")

    val onboardingCompletedFlow: Flow<Boolean> = combine(
        context.jarkaDataStore.data.catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        },
        testOnboardingOverrideFlow
    ) { prefs, override ->
        override ?: (prefs[keyOnboardingCompleted] ?: false)
    }

    val autoLocationPromptedOnceFlow: Flow<Boolean> = context.jarkaDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .let { flow ->
            kotlinx.coroutines.flow.flow {
                flow.collect { prefs ->
                    emit(prefs[keyAutoLocationRequested] ?: false)
                }
            }
        }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        if (testOnboardingOverrideFlow.value != null) {
            testOnboardingOverrideFlow.value = completed
        }
        context.jarkaDataStore.edit { prefs ->
            prefs[keyOnboardingCompleted] = completed
        }
    }

    suspend fun markAutoLocationPrompted() {
        context.jarkaDataStore.edit { prefs ->
            prefs[keyAutoLocationRequested] = true
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: AppPreferencesRepository? = null

        private val testOnboardingOverrideFlow = MutableStateFlow<Boolean?>(null)

        @VisibleForTesting
        internal fun setOnboardingCompletedOverrideForTest(completed: Boolean?) {
            testOnboardingOverrideFlow.value = completed
        }

        fun getInstance(context: Context): AppPreferencesRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AppPreferencesRepository(context.applicationContext).also {
                    INSTANCE = it
                }
            }
        }
    }
}
