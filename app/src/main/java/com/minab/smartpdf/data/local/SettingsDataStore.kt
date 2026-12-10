package com.minab.smartpdf.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.minab.smartpdf.domain.model.AppSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "minab_settings")

class SettingsDataStore(
    private val context: Context,
    private val json: Json
) {
    private val settingsKey = stringPreferencesKey("app_settings_json")

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val raw = prefs[settingsKey] ?: return@map AppSettings()
        runCatching { json.decodeFromString<AppSettings>(raw) }.getOrDefault(AppSettings())
    }

    suspend fun getSnapshot(): AppSettings = settingsFlow.first()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs ->
            val current = prefs[settingsKey]?.let {
                runCatching { json.decodeFromString<AppSettings>(it) }.getOrNull()
            } ?: AppSettings()
            prefs[settingsKey] = json.encodeToString(transform(current))
        }
    }

    suspend fun addTokenUsage(inputTokens: Long, outputTokens: Long) {
        if (inputTokens <= 0 && outputTokens <= 0) return
        val currentMonth = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
        update { s ->
            if (s.tokenMonthKey != currentMonth) {
                s.copy(
                    tokenMonthKey = currentMonth,
                    monthlyInputTokens = inputTokens,
                    monthlyOutputTokens = outputTokens
                )
            } else {
                s.copy(
                    monthlyInputTokens = s.monthlyInputTokens + inputTokens,
                    monthlyOutputTokens = s.monthlyOutputTokens + outputTokens
                )
            }
        }
    }

    suspend fun resetToDefaults() {
        update { current ->
            AppSettings(
                hasCompletedOnboarding = current.hasCompletedOnboarding,
                hasAcceptedExternalAiDisclosure = current.hasAcceptedExternalAiDisclosure
            )
        }
    }
}
