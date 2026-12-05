package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "folionote_prefs")

class PreferencesStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LAST_NOTEBOOK_ID = stringPreferencesKey("last_notebook_id")
        val LAST_SECTION_ID = stringPreferencesKey("last_section_id")
        val LAST_PAGE_ID = stringPreferencesKey("last_page_id")
        val STYLUS_ONLY_MODE = booleanPreferencesKey("stylus_only_mode")
    }

    val themeMode: Flow<AppThemeMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE] ?: AppThemeMode.SYSTEM.name
        runCatching { AppThemeMode.valueOf(raw) }.getOrDefault(AppThemeMode.SYSTEM)
    }

    val stylusOnlyMode: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.STYLUS_ONLY_MODE] ?: false
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setStylusOnlyMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.STYLUS_ONLY_MODE] = enabled }
    }

    suspend fun saveLastOpened(notebookId: String, sectionId: String, pageId: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_NOTEBOOK_ID] = notebookId
            prefs[Keys.LAST_SECTION_ID] = sectionId
            prefs[Keys.LAST_PAGE_ID] = pageId
        }
    }

    suspend fun getLastOpened(): Triple<String?, String?, String?> {
        val prefs = context.dataStore.data.first()
        return Triple(
            prefs[Keys.LAST_NOTEBOOK_ID],
            prefs[Keys.LAST_SECTION_ID],
            prefs[Keys.LAST_PAGE_ID]
        )
    }
}
