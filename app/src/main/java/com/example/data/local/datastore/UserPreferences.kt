package com.example.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "serene_focus_preferences")

class UserPreferences(private val context: Context) {

    companion object {
        private val KEY_ONBOARDED = booleanPreferencesKey("has_completed_onboarding")
        private val KEY_DND_SYNC = booleanPreferencesKey("dnd_sync_enabled")
        private val KEY_NOTIFS_ENABLED = booleanPreferencesKey("notifications_enabled")
        private val KEY_NUDGES_ENABLED = booleanPreferencesKey("nudges_enabled")
        private val KEY_WEEKLY_DIGEST_ENABLED = booleanPreferencesKey("weekly_digest_enabled")
        private val KEY_MOTIVATIONAL_NOTIFS_ENABLED = booleanPreferencesKey("motivational_notifs_enabled")
        private val KEY_LAST_MOTIVATIONAL_NOTIF_DATE = stringPreferencesKey("last_motivational_notif_date")
        private val KEY_SELECTED_THEME = stringPreferencesKey("selected_theme")
        private val KEY_PILL_BG_STYLE = stringPreferencesKey("pill_bg_style")
    }

    val isOnboardedFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_ONBOARDED] ?: false
    }

    val isDndSyncEnabledFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_DND_SYNC] ?: false
    }

    val isNotificationsEnabledFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_NOTIFS_ENABLED] ?: true
    }

    val isNudgesEnabledFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_NUDGES_ENABLED] ?: true
    }

    val isWeeklyDigestEnabledFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_WEEKLY_DIGEST_ENABLED] ?: true
    }

    val isMotivationalNotifsEnabledFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_MOTIVATIONAL_NOTIFS_ENABLED] ?: true
    }

    val lastMotivationalNotifDateFlow: Flow<String?> = context.dataStore.data.map { preferences ->
        preferences[KEY_LAST_MOTIVATIONAL_NOTIF_DATE]
    }

    val selectedThemeFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[KEY_SELECTED_THEME] ?: "system"
    }

    val pillBgStyleFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[KEY_PILL_BG_STYLE] ?: "dark"
    }

    suspend fun setOnboarded(completed: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_ONBOARDED] = completed
        }
    }

    suspend fun setDndSyncEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_DND_SYNC] = enabled
        }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_NOTIFS_ENABLED] = enabled
        }
    }

    suspend fun setNudgesEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_NUDGES_ENABLED] = enabled
        }
    }

    suspend fun setWeeklyDigestEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_WEEKLY_DIGEST_ENABLED] = enabled
        }
    }

    suspend fun setMotivationalNotifsEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_MOTIVATIONAL_NOTIFS_ENABLED] = enabled
        }
    }

    suspend fun setLastMotivationalNotifDate(dateStr: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_LAST_MOTIVATIONAL_NOTIF_DATE] = dateStr
        }
    }

    suspend fun setSelectedTheme(theme: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_SELECTED_THEME] = theme
        }
    }

    suspend fun setPillBgStyle(style: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_PILL_BG_STYLE] = style
        }
    }
}
