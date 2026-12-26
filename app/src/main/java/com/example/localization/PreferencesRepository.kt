package com.example.localization

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.jlsnPrefsDataStore by preferencesDataStore(name = "jlsn_track_prefs")

class PreferencesRepository(private val context: Context) {
    private val keyLanguage = stringPreferencesKey("language")
    private val keyDarkTheme = booleanPreferencesKey("dark_theme")
    private val keyNotifAnnouncements = booleanPreferencesKey("notif_announcements")
    private val keyNotifTeamChat = booleanPreferencesKey("notif_team_chat")
    private val keyNotifActivity = booleanPreferencesKey("notif_activity")
    private val keyAdminDemoMode = booleanPreferencesKey("admin_demo_mode")

    val languageFlow: Flow<AppLanguage> = context.jlsnPrefsDataStore.data.map { prefs ->
        AppLanguage.fromCode(prefs[keyLanguage])
    }

    val darkThemeFlow: Flow<Boolean?> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyDarkTheme]
    }

    val notifAnnouncementsFlow: Flow<Boolean> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyNotifAnnouncements] ?: true
    }

    val notifTeamChatFlow: Flow<Boolean> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyNotifTeamChat] ?: true
    }

    val notifActivityFlow: Flow<Boolean> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyNotifActivity] ?: true
    }

    val adminDemoModeFlow: Flow<Boolean> = context.jlsnPrefsDataStore.data.map { prefs ->
        prefs[keyAdminDemoMode] ?: false
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.jlsnPrefsDataStore.edit { prefs ->
            prefs[keyLanguage] = language.code
        }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.jlsnPrefsDataStore.edit { prefs ->
            prefs[keyDarkTheme] = enabled
        }
    }

    suspend fun setNotifAnnouncements(enabled: Boolean) {
        context.jlsnPrefsDataStore.edit { prefs ->
            prefs[keyNotifAnnouncements] = enabled
        }
    }

    suspend fun setNotifTeamChat(enabled: Boolean) {
        context.jlsnPrefsDataStore.edit { prefs ->
            prefs[keyNotifTeamChat] = enabled
        }
    }

    suspend fun setNotifActivity(enabled: Boolean) {
        context.jlsnPrefsDataStore.edit { prefs ->
            prefs[keyNotifActivity] = enabled
        }
    }

    suspend fun setAdminDemoMode(enabled: Boolean) {
        context.jlsnPrefsDataStore.edit { prefs ->
            prefs[keyAdminDemoMode] = enabled
        }
    }
}
