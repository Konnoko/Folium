package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppLanguage
import com.example.data.model.LibraryViewMode
import com.example.data.model.ReaderPreferences
import com.example.data.model.TranslatorPreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.readerDataStore: DataStore<Preferences> by preferencesDataStore(name = "folio_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val FONT_SIZE_SP = floatPreferencesKey("font_size_sp")
        val LINE_HEIGHT_MULT = floatPreferencesKey("line_height_mult")
        val TRANSLATOR_PREF = stringPreferencesKey("translator_pref")
        val PDF_DARK_FILTER = booleanPreferencesKey("pdf_dark_filter")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val LIBRARY_VIEW_MODE = stringPreferencesKey("library_view_mode")
        val STARTER_SEEDED = booleanPreferencesKey("starter_seeded")
    }

    val preferences: Flow<ReaderPreferences> = context.readerDataStore.data.map { prefs ->
        ReaderPreferences(
            isDarkMode = prefs[Keys.DARK_MODE] ?: false,
            fontSizeSp = prefs[Keys.FONT_SIZE_SP] ?: 18f,
            lineHeightMultiplier = prefs[Keys.LINE_HEIGHT_MULT] ?: 1.55f,
            translatorPreference = TranslatorPreference.fromId(
                prefs[Keys.TRANSLATOR_PREF] ?: TranslatorPreference.ASK.id
            ),
            pdfDarkFilter = prefs[Keys.PDF_DARK_FILTER] ?: true,
            appLanguage = AppLanguage.fromId(prefs[Keys.APP_LANGUAGE] ?: AppLanguage.ES.id),
            libraryViewMode = LibraryViewMode.fromId(prefs[Keys.LIBRARY_VIEW_MODE] ?: LibraryViewMode.LIST.id)
        )
    }

    val isStarterSeeded: Flow<Boolean> = context.readerDataStore.data.map { prefs ->
        prefs[Keys.STARTER_SEEDED] ?: false
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.readerDataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setFontSize(sizeSp: Float) {
        context.readerDataStore.edit { it[Keys.FONT_SIZE_SP] = sizeSp.coerceIn(13f, 28f) }
    }

    suspend fun setLineHeightMultiplier(multiplier: Float) {
        context.readerDataStore.edit { it[Keys.LINE_HEIGHT_MULT] = multiplier.coerceIn(1.2f, 2.0f) }
    }

    suspend fun setTranslatorPreference(pref: TranslatorPreference) {
        context.readerDataStore.edit { it[Keys.TRANSLATOR_PREF] = pref.id }
    }

    suspend fun setPdfDarkFilter(enabled: Boolean) {
        context.readerDataStore.edit { it[Keys.PDF_DARK_FILTER] = enabled }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.readerDataStore.edit { it[Keys.APP_LANGUAGE] = language.id }
    }

    suspend fun setLibraryViewMode(mode: LibraryViewMode) {
        context.readerDataStore.edit { it[Keys.LIBRARY_VIEW_MODE] = mode.id }
    }

    suspend fun markStarterSeeded() {
        context.readerDataStore.edit { it[Keys.STARTER_SEEDED] = true }
    }
}
