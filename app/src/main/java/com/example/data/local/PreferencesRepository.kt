package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppPreferences
import com.example.data.model.ExtractionMode
import com.example.data.model.LibraryLayout
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.reelVaultDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "reelvault_preferences"
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val EXTRACTION_MODE = stringPreferencesKey("extraction_mode")
        val CUSTOM_API_URL = stringPreferencesKey("custom_api_base_url")
        val AUTO_PASTE = booleanPreferencesKey("auto_paste_clipboard")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only_downloads")
        val LIBRARY_LAYOUT = stringPreferencesKey("library_layout")
    }

    val preferencesFlow: Flow<AppPreferences> = context.reelVaultDataStore.data.map { prefs ->
        val mode = prefs[Keys.EXTRACTION_MODE]?.let { raw ->
            runCatching { ExtractionMode.valueOf(raw) }.getOrNull()
        } ?: ExtractionMode.AUTO

        val layout = prefs[Keys.LIBRARY_LAYOUT]?.let { raw ->
            runCatching { LibraryLayout.valueOf(raw) }.getOrNull()
        } ?: LibraryLayout.GRID

        AppPreferences(
            extractionMode = mode,
            customApiBaseUrl = prefs[Keys.CUSTOM_API_URL].orEmpty(),
            autoPasteClipboard = prefs[Keys.AUTO_PASTE] ?: true,
            wifiOnlyDownloads = prefs[Keys.WIFI_ONLY] ?: false,
            libraryLayout = layout
        )
    }

    suspend fun current(): AppPreferences = preferencesFlow.first()

    suspend fun setExtractionMode(mode: ExtractionMode) {
        context.reelVaultDataStore.edit { it[Keys.EXTRACTION_MODE] = mode.name }
    }

    suspend fun setCustomApiBaseUrl(url: String) {
        context.reelVaultDataStore.edit { it[Keys.CUSTOM_API_URL] = url.trim().trimEnd('/') }
    }

    suspend fun setAutoPasteClipboard(enabled: Boolean) {
        context.reelVaultDataStore.edit { it[Keys.AUTO_PASTE] = enabled }
    }

    suspend fun setWifiOnlyDownloads(enabled: Boolean) {
        context.reelVaultDataStore.edit { it[Keys.WIFI_ONLY] = enabled }
    }

    suspend fun setLibraryLayout(layout: LibraryLayout) {
        context.reelVaultDataStore.edit { it[Keys.LIBRARY_LAYOUT] = layout.name }
    }
}
