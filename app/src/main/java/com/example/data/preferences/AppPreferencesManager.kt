package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "king_classes_prefs")

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

enum class AppLanguage(val code: String, val nativeLabel: String) {
    ENGLISH("en", "English"),
    HINDI("hi", "हिन्दी"),
    SPANISH("es", "Español")
}

data class AppUserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val offlineCourseIds: Set<String> = emptySet(),
    val guestMode: Boolean = false
)

class AppPreferencesManager(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_mode")
    private val languageKey = stringPreferencesKey("app_language")
    private val offlineCoursesKey = stringSetPreferencesKey("offline_course_ids")
    private val guestModeKey = booleanPreferencesKey("guest_mode")

    val settingsFlow: Flow<AppUserSettings> = context.dataStore.data.map { prefs ->
        val theme = prefs[themeKey]?.let { raw ->
            enumValues<ThemeMode>().firstOrNull { it.name == raw }
        } ?: ThemeMode.SYSTEM

        val lang = prefs[languageKey]?.let { code ->
            AppLanguage.entries.firstOrNull { it.code == code }
        } ?: AppLanguage.ENGLISH

        val offlineIds = prefs[offlineCoursesKey] ?: emptySet()
        val guestMode = prefs[guestModeKey] ?: false

        AppUserSettings(
            themeMode = theme,
            language = lang,
            offlineCourseIds = offlineIds,
            guestMode = guestMode
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[themeKey] = mode.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[languageKey] = language.code }
    }

    suspend fun setCourseOffline(courseId: String, enabled: Boolean) {
        context.dataStore.edit { prefs ->
            val current = prefs[offlineCoursesKey]?.toMutableSet() ?: mutableSetOf()
            if (enabled) current.add(courseId) else current.remove(courseId)
            prefs[offlineCoursesKey] = current
        }
    }

    suspend fun setGuestMode(enabled: Boolean) {
        context.dataStore.edit { it[guestModeKey] = enabled }
    }
}
