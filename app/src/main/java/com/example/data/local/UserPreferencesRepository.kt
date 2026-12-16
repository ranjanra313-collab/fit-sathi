package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppPreferences
import com.example.data.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.fitSathiDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "fitsathi_preferences"
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val NAME = stringPreferencesKey("user_name")
        val AGE = intPreferencesKey("user_age")
        val HEIGHT_CM = intPreferencesKey("user_height_cm")
        val WEIGHT_KG = intPreferencesKey("user_weight_kg")
        val DAILY_STEP_GOAL = intPreferencesKey("daily_step_goal")

        val DARK_MODE = booleanPreferencesKey("is_dark_mode")
        val DEMO_WATCH_MODE = booleanPreferencesKey("is_demo_watch_mode")
        val PAIRED_WATCH_NAME = stringPreferencesKey("paired_watch_name")
        val PAIRED_WATCH_ADDRESS = stringPreferencesKey("paired_watch_address")
    }

    val userProfile: Flow<UserProfile> = context.fitSathiDataStore.data.map { prefs ->
        UserProfile(
            name = prefs[Keys.NAME] ?: "Mitra",
            age = prefs[Keys.AGE] ?: 34,
            heightCm = prefs[Keys.HEIGHT_CM] ?: 170,
            weightKg = prefs[Keys.WEIGHT_KG] ?: 68,
            dailyStepGoal = prefs[Keys.DAILY_STEP_GOAL] ?: 8000,
        )
    }

    val appPreferences: Flow<AppPreferences> = context.fitSathiDataStore.data.map { prefs ->
        AppPreferences(
            isDarkMode = prefs[Keys.DARK_MODE] ?: false,
            isDemoWatchMode = prefs[Keys.DEMO_WATCH_MODE] ?: false,
            pairedWatchName = prefs[Keys.PAIRED_WATCH_NAME] ?: "",
            pairedWatchAddress = prefs[Keys.PAIRED_WATCH_ADDRESS] ?: "",
        )
    }

    suspend fun updateProfile(profile: UserProfile) {
        context.fitSathiDataStore.edit { prefs ->
            prefs[Keys.NAME] = profile.name.trim().ifEmpty { "Mitra" }
            prefs[Keys.AGE] = profile.age.coerceIn(10, 110)
            prefs[Keys.HEIGHT_CM] = profile.heightCm.coerceIn(90, 240)
            prefs[Keys.WEIGHT_KG] = profile.weightKg.coerceIn(25, 250)
            prefs[Keys.DAILY_STEP_GOAL] = profile.dailyStepGoal.coerceIn(1000, 50000)
        }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.fitSathiDataStore.edit { prefs ->
            prefs[Keys.DARK_MODE] = enabled
        }
    }

    suspend fun setDemoWatchMode(enabled: Boolean) {
        context.fitSathiDataStore.edit { prefs ->
            prefs[Keys.DEMO_WATCH_MODE] = enabled
        }
    }

    suspend fun setPairedWatch(name: String, address: String) {
        context.fitSathiDataStore.edit { prefs ->
            prefs[Keys.PAIRED_WATCH_NAME] = name
            prefs[Keys.PAIRED_WATCH_ADDRESS] = address
        }
    }
}
