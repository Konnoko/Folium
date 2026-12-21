package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppLanguage
import com.example.data.model.AppTheme
import com.example.data.model.LibraryViewMode
import com.example.data.model.ReaderPreferences
import com.example.data.model.ReadingTheme
import com.example.data.model.SingleTapZone
import com.example.data.model.TapZoneConfig
import com.example.data.model.TapZoneShape
import com.example.data.model.TranslatorPreference
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.emptyPreferences
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.readerDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "folio_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val APP_THEME = stringPreferencesKey("app_theme")
        val READING_THEME = stringPreferencesKey("reading_theme")
        val FONT_SIZE_SP = floatPreferencesKey("font_size_sp")
        val LINE_HEIGHT_MULT = floatPreferencesKey("line_height_mult")
        val TRANSLATOR_PREF = stringPreferencesKey("translator_pref")
        val PDF_DARK_FILTER = booleanPreferencesKey("pdf_dark_filter")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val LIBRARY_VIEW_MODE = stringPreferencesKey("library_view_mode")
        val TAP_TURN_PAGES = booleanPreferencesKey("tap_turn_pages")
        val HAS_SEEN_TAP_ZONES_GUIDE = booleanPreferencesKey("has_seen_tap_zones_guide")
        val HAS_SEEN_SELECTION_ADJUST_GUIDE = booleanPreferencesKey("has_seen_selection_adjust_guide")
        val PREV_ZONE_X = floatPreferencesKey("prev_zone_x")
        val PREV_ZONE_Y = floatPreferencesKey("prev_zone_y")
        val PREV_ZONE_W = floatPreferencesKey("prev_zone_w")
        val PREV_ZONE_H = floatPreferencesKey("prev_zone_h")
        val PREV_ZONE_SHAPE = stringPreferencesKey("prev_zone_shape")
        val NEXT_ZONE_X = floatPreferencesKey("next_zone_x")
        val NEXT_ZONE_Y = floatPreferencesKey("next_zone_y")
        val NEXT_ZONE_W = floatPreferencesKey("next_zone_w")
        val NEXT_ZONE_H = floatPreferencesKey("next_zone_h")
        val NEXT_ZONE_SHAPE = stringPreferencesKey("next_zone_shape")
        val TAP_ZONE_TRANSPARENCY = floatPreferencesKey("tap_zone_transparency")
        val AUTO_SCAN_FOLIUM_FOLDER = booleanPreferencesKey("auto_scan_folium_folder")
        val FOLIUM_FOLDER_URI = stringPreferencesKey("folium_folder_uri")
        val KNOWN_FOLIUM_FILES = stringSetPreferencesKey("known_folium_files")
        val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")
        val STARTER_SEEDED = booleanPreferencesKey("starter_seeded")
        val STARTER_VERSION = intPreferencesKey("starter_version")
        val SHOW_READER_OCR_BUTTON = booleanPreferencesKey("show_reader_ocr_button")
    }

    val preferences: Flow<ReaderPreferences> = context.readerDataStore.data
        .catch { err ->
            if (err is IOException) emit(emptyPreferences()) else throw err
        }
        .map { prefs ->
        val resolvedTheme = prefs[Keys.APP_THEME]?.let { AppTheme.fromId(it) }
            ?: if (prefs[Keys.DARK_MODE] == true) AppTheme.DARK else AppTheme.LIGHT
        val resolvedReadingTheme = prefs[Keys.READING_THEME]?.let { ReadingTheme.fromId(it) }
            ?: if (resolvedTheme == AppTheme.DARK) ReadingTheme.BLACK else ReadingTheme.WHITE

        ReaderPreferences(
            appTheme = resolvedTheme,
            readingTheme = resolvedReadingTheme,
            fontSizeSp = prefs[Keys.FONT_SIZE_SP] ?: 18f,
            lineHeightMultiplier = prefs[Keys.LINE_HEIGHT_MULT] ?: 1.55f,
            translatorPreference = TranslatorPreference.fromId(
                prefs[Keys.TRANSLATOR_PREF] ?: TranslatorPreference.ASK.id
            ),
            pdfDarkFilter = prefs[Keys.PDF_DARK_FILTER] ?: true,
            appLanguage = prefs[Keys.APP_LANGUAGE]?.let { AppLanguage.fromId(it) } ?: AppLanguage.deviceDefault(),
            libraryViewMode = LibraryViewMode.fromId(prefs[Keys.LIBRARY_VIEW_MODE] ?: LibraryViewMode.LIST.id),
            tapTurnPagesEnabled = prefs[Keys.TAP_TURN_PAGES] ?: true,
            hasSeenTapZonesGuide = prefs[Keys.HAS_SEEN_TAP_ZONES_GUIDE] ?: false,
            hasSeenSelectionAdjustGuide = prefs[Keys.HAS_SEEN_SELECTION_ADJUST_GUIDE] ?: false,
            tapZoneConfig = TapZoneConfig(
                prevZone = SingleTapZone(
                    xFraction = prefs[Keys.PREV_ZONE_X] ?: TapZoneConfig.defaultPrevZone().xFraction,
                    yFraction = prefs[Keys.PREV_ZONE_Y] ?: TapZoneConfig.defaultPrevZone().yFraction,
                    widthFraction = prefs[Keys.PREV_ZONE_W] ?: TapZoneConfig.defaultPrevZone().widthFraction,
                    heightFraction = prefs[Keys.PREV_ZONE_H] ?: TapZoneConfig.defaultPrevZone().heightFraction,
                    shape = TapZoneShape.fromId(prefs[Keys.PREV_ZONE_SHAPE] ?: TapZoneShape.RECTANGLE.id)
                ),
                nextZone = SingleTapZone(
                    xFraction = prefs[Keys.NEXT_ZONE_X] ?: TapZoneConfig.defaultNextZone().xFraction,
                    yFraction = prefs[Keys.NEXT_ZONE_Y] ?: TapZoneConfig.defaultNextZone().yFraction,
                    widthFraction = prefs[Keys.NEXT_ZONE_W] ?: TapZoneConfig.defaultNextZone().widthFraction,
                    heightFraction = prefs[Keys.NEXT_ZONE_H] ?: TapZoneConfig.defaultNextZone().heightFraction,
                    shape = TapZoneShape.fromId(prefs[Keys.NEXT_ZONE_SHAPE] ?: TapZoneShape.RECTANGLE.id)
                ),
                transparencyPercent = prefs[Keys.TAP_ZONE_TRANSPARENCY] ?: 100f
            ).clamped(),
            autoScanFoliumFolder = prefs[Keys.AUTO_SCAN_FOLIUM_FOLDER] ?: true,
            foliumFolderUri = prefs[Keys.FOLIUM_FOLDER_URI],
            hasCompletedOnboarding = prefs[Keys.HAS_COMPLETED_ONBOARDING] ?: false,
            showReaderOcrButton = prefs[Keys.SHOW_READER_OCR_BUTTON] ?: true
        )
    }

    val starterVersion: Flow<Int> = context.readerDataStore.data
        .catch { err ->
            if (err is IOException) emit(emptyPreferences()) else throw err
        }
        .map { prefs ->
            prefs[Keys.STARTER_VERSION] ?: if (prefs[Keys.STARTER_SEEDED] == true) 1 else 0
        }

    suspend fun setAppTheme(theme: AppTheme) {
        context.readerDataStore.edit {
            it[Keys.APP_THEME] = theme.id
            it[Keys.DARK_MODE] = (theme == AppTheme.DARK)
        }
    }

    suspend fun setReadingTheme(theme: ReadingTheme) {
        context.readerDataStore.edit {
            it[Keys.READING_THEME] = theme.id
        }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        setAppTheme(if (enabled) AppTheme.DARK else AppTheme.LIGHT)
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

    suspend fun setShowReaderOcrButton(enabled: Boolean) {
        context.readerDataStore.edit { it[Keys.SHOW_READER_OCR_BUTTON] = enabled }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.readerDataStore.edit { it[Keys.APP_LANGUAGE] = language.id }
    }

    suspend fun setLibraryViewMode(mode: LibraryViewMode) {
        context.readerDataStore.edit { it[Keys.LIBRARY_VIEW_MODE] = mode.id }
    }

    suspend fun setAutoScanFoliumFolder(enabled: Boolean) {
        context.readerDataStore.edit { it[Keys.AUTO_SCAN_FOLIUM_FOLDER] = enabled }
    }

    suspend fun setFoliumFolderUri(uri: String?) {
        context.readerDataStore.edit {
            if (uri.isNullOrBlank()) {
                it.remove(Keys.FOLIUM_FOLDER_URI)
            } else {
                it[Keys.FOLIUM_FOLDER_URI] = uri
            }
        }
    }

    suspend fun getKnownFoliumFiles(): Set<String> = runCatching {
        context.readerDataStore.data
            .catch { err ->
                if (err is IOException) emit(emptyPreferences()) else throw err
            }
            .first()[Keys.KNOWN_FOLIUM_FILES] ?: emptySet()
    }.getOrDefault(emptySet())

    suspend fun addKnownFoliumFiles(keys: Collection<String>) {
        if (keys.isEmpty()) return
        context.readerDataStore.edit {
            val current = it[Keys.KNOWN_FOLIUM_FILES] ?: emptySet()
            it[Keys.KNOWN_FOLIUM_FILES] = current + keys
        }
    }

    suspend fun markOnboardingCompleted() {
        context.readerDataStore.edit { it[Keys.HAS_COMPLETED_ONBOARDING] = true }
    }

    suspend fun setTapTurnPagesEnabled(enabled: Boolean) {
        context.readerDataStore.edit { it[Keys.TAP_TURN_PAGES] = enabled }
    }

    suspend fun markTapZonesGuideSeen() {
        context.readerDataStore.edit { it[Keys.HAS_SEEN_TAP_ZONES_GUIDE] = true }
    }

    suspend fun resetTapZonesGuide() {
        context.readerDataStore.edit { it[Keys.HAS_SEEN_TAP_ZONES_GUIDE] = false }
    }

    suspend fun markSelectionAdjustGuideSeen() {
        context.readerDataStore.edit { it[Keys.HAS_SEEN_SELECTION_ADJUST_GUIDE] = true }
    }

    suspend fun setTapZoneConfig(config: TapZoneConfig) {
        val safe = config.clamped()
        context.readerDataStore.edit {
            it[Keys.PREV_ZONE_X] = safe.prevZone.xFraction
            it[Keys.PREV_ZONE_Y] = safe.prevZone.yFraction
            it[Keys.PREV_ZONE_W] = safe.prevZone.widthFraction
            it[Keys.PREV_ZONE_H] = safe.prevZone.heightFraction
            it[Keys.PREV_ZONE_SHAPE] = safe.prevZone.shape.id

            it[Keys.NEXT_ZONE_X] = safe.nextZone.xFraction
            it[Keys.NEXT_ZONE_Y] = safe.nextZone.yFraction
            it[Keys.NEXT_ZONE_W] = safe.nextZone.widthFraction
            it[Keys.NEXT_ZONE_H] = safe.nextZone.heightFraction
            it[Keys.NEXT_ZONE_SHAPE] = safe.nextZone.shape.id

            it[Keys.TAP_ZONE_TRANSPARENCY] = safe.transparencyPercent
        }
    }

    suspend fun setTapZoneTransparency(percent: Float) {
        context.readerDataStore.edit {
            it[Keys.TAP_ZONE_TRANSPARENCY] = percent.coerceIn(0f, 100f)
        }
    }

    suspend fun resetTapZoneConfig() {
        setTapZoneConfig(TapZoneConfig())
    }

    suspend fun markStarterVersion(version: Int) {
        context.readerDataStore.edit {
            it[Keys.STARTER_SEEDED] = true
            it[Keys.STARTER_VERSION] = version
        }
    }
}
