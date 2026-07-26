package com.orgvoice.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsDataStore(private val context: Context) {
    companion object {
        val ORGZLY_TREE_URI = stringPreferencesKey("orgzly_tree_uri")
        val TARGET_FILENAME = stringPreferencesKey("target_filename")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val LLM_MODEL = stringPreferencesKey("llm_model")
    }

    val orgzlyTreeUri: Flow<String?> = context.dataStore.data.map { it[ORGZLY_TREE_URI] }
    
    val targetFilename: Flow<String> = context.dataStore.data.map { 
        it[TARGET_FILENAME] ?: "inbox.org" 
    }
    
    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        prefs[THEME_MODE]?.let { name -> 
            try {
                ThemeMode.valueOf(name)
            } catch (e: IllegalArgumentException) {
                ThemeMode.SYSTEM
            }
        } ?: ThemeMode.SYSTEM
    }
    
    val onboardingCompleted: Flow<Boolean> = context.dataStore.data.map { 
        it[ONBOARDING_COMPLETED] ?: false 
    }

    val llmModel: Flow<String> = context.dataStore.data.map { 
        it[LLM_MODEL] ?: "gemini-2.5-flash"
    }

    suspend fun setOrgzlyTreeUri(uri: String?) {
        context.dataStore.edit { prefs ->
            if (uri != null) {
                prefs[ORGZLY_TREE_URI] = uri
            } else {
                prefs.remove(ORGZLY_TREE_URI)
            }
        }
    }

    suspend fun setTargetFilename(filename: String) {
        context.dataStore.edit { prefs ->
            prefs[TARGET_FILENAME] = filename
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[THEME_MODE] = mode.name
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun setLlmModel(model: String) {
        context.dataStore.edit { prefs ->
            prefs[LLM_MODEL] = model
        }
    }
}
